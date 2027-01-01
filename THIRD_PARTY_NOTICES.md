# 第三方组件与源码来源台账

**重要：本清单是核查台账，不是授权证明。** “待核验”项目在取得对应上游许可证、NOTICE 和再分发依据前，不得标记为合规完成，也不得将自有源码 LICENSE 套用到这些文件。

## 本地 JAR（`app/libs/`）

| 文件/版本 | SHA-256 | 来源/许可证/NOTICE | 状态 |
|---|---|---|---|
| JsoupXpath 2.5.0 | `7dc3feccbc5b6e0accf5970fea715818668c602f74cfde5f0bb86c73d841f717` | 上游坐标与许可证待核验 | 待核验 |
| accessors-smart 2.4.9 | `accdd5c7ac4c49b155890aaea1ffca2a9ccd5826b562dd95a99fc1887003e031` | 上游坐标与许可证待核验 | 待核验 |
| gson 2.10.1 | `4241c14a7727c34feea6507ec801318a3d4a90f070e4525681079fb94ee4c593` | Google Gson；Apache-2.0（需随包保留许可文本） | 待随包核验 |
| hutool-crypto 5.8.0.M1 | `c191098ef0a458be983fdd34afd5bb6d0b94e29542b783cf1f178bc891b2b7be` | Hutool 上游与许可证待核验 | 待核验 |
| jackson-annotations 2.13.4 | `ac5b27a634942391ca113850ee7db01df1499a240174021263501c05fc653b44` | FasterXML Jackson；Apache-2.0 | 待随包核验 |
| jackson-core 2.13.4 | `4c2e043200edd9ee7ba6fc378bd5c17784a5bf2388e152d208068b51fd0839cf` | FasterXML Jackson；Apache-2.0 | 待随包核验 |
| jackson-databind 2.13.4 | `c9faff420d9e2c7e1e4711dbeebec2506a32c9942027211c5c293d8d87807eb6` | FasterXML Jackson；Apache-2.0 | 待随包核验 |
| jackson-module-kotlin 2.13.4 | `11259eac19533c0cf6d1ed29c8f4df725d8dfe8dd614156aaa43bfc81e990fe2` | FasterXML Jackson；Apache-2.0 | 待随包核验 |
| json-path 2.6.0 | `c175df1eb0cb14dc5adc9f19a1566c7d16d7e419c48dc1771aec8d1852790f4b` | Jayway JsonPath；Apache-2.0 | 待随包核验 |
| json-smart 2.4.10 | `70cab5e9488630dc631b1fc6e7fa550d95cddd19ba14db39ceca7cabfbd4e5ae` | net.minidev；Apache-2.0（核对具体制品） | 待随包核验 |
| kotlin-logging-jvm 3.0.0 | `1b2cf0090025ed12a1455b01d78e1797deea92f739cb38291e2b44e287d33750` | kotlin-logging 上游；Apache-2.0（核对制品） | 待随包核验 |
| logging-interceptor 4.12.0 | `f3e8d5f0903c250c2b55d2f47fcfe008e80634385da8385161c7a63aaed0c74c` | OkHttp；Apache-2.0 | 待随包核验 |
| retrofit 2.9.0 | `e6ea1929c46852f5bec66ab3357da383476cef4e8d1deefdbf195b79cc4d6581` | Square Retrofit；Apache-2.0 | 待随包核验 |
| rhino 1.7.13-1 | `7da887064c8845ace3d08cfa133464bacdb286620ca938e2a88ba09f34a8f00f` | Mozilla Rhino；MPL-2.0（需确认该 fork 制品） | 待核验 |

Round98 起，`rhino-1.7.13-1.jar` 被阅读书源模块实际用于每书源独立的 `RhinoScriptEngine`。这不改变该制品的许可证/来源核验状态；对外分发前仍须补充 fork 来源、许可证文本和再分发证明。音乐模块的 QuickJS wrapper 与该 Rhino 运行时不是同一依赖。
| slf4j-api 2.0.13 | `e7c2a48e8515ba1f49fa637d57b4e2f590b3f5bd97407ac699c3aa5efb1204a9` | SLF4J；MIT | 待随包核验 |

## 源码移植模块（Round135）

| 模块 | 上游 | 许可 | 移植范围 | 状态 |
|---|---|---|---|---|
| `:reader-core` | `https://github.com/dlgt7/legado`（Legado 社区 fork；官方 `gedoor/legado` 仓库已清空） | GPL-3.0，全文 `reader-core/NOTICE/LEGADO_GPL-3.0.txt` | TXT 分章算法、EPUB 目录/元数据、编码探测、`txtTocRule.json` 26 条规则 | 许可文本已随源码保留；与工程 AGPL-3.0 组合分发需在对外发布前复核 |
| `app/filetools/direct` | `https://github.com/XNova65/XNova-FastShare` | MIT，全文 `app/src/main/assets/licenses/FASTSHARE_MIT.txt` | 发现报文、TLS 证书固定、控制帧、1 MiB 文件块、断点续传、SHA-256 完成帧 | 协议与网络层已重写；相机/配对/Windows 端未引入 |

FastShare 移植为**源码级重写，不是二进制 AAR/Flutter/Rust 依赖**；旧 `localsend-core/`、`integrations/localsend/` 与 `third_party/LocalSend-reference/` 已从源码树移除。

## QuickJS native wrapper

| 文件 | SHA-256 | 当前可确认来源 | 状态 |
|---|---|---|---|
| `jniLibs/arm64-v8a/libquickjs-android-wrapper.so` | `fbbc2a5a8cc6dcf18b57aa13f41af44b8ae075f2f4b72836b494d364fa188d47` | Gradle 注释称从 MobMusic APK 提取；未见授权证明 | **阻塞发布** |
| `jniLibs/armeabi-v7a/libquickjs-android-wrapper.so` | `4e696fc62ec1691d6662148eb699018959874ae2c2c60034507710623db04f5b` | 同上 | **阻塞发布** |
| `jniLibs/x86_64/libquickjs-android-wrapper.so` | `fcdb0107af9f539b5fc580f86b82437f307ba6e7db5ab2ac51978c6a3883e568` | 同上 | **阻塞发布** |

必须补充：MobMusic 正式项目/版本/来源、APK 提取授权、wrapper 源码、QuickJS 引擎版本与许可证、编译脚本/参数、每个 ABI 的可复现构建与 NOTICE。若不能提供，替换为来源清晰且允许 Android 再分发的依赖。

## Gradle 声明依赖（节选，需生成完整 SBOM）

- ZXing Core 3.5.3 — Apache-2.0
- PDFBox Android 2.0.27.0 — Apache-2.0（同时核对其依赖）
- Commons Compress 1.28.0 — Apache-2.0
- Jsoup 1.18.3 — MIT
- Haze Android 0.4.0 — Apache-2.0（核对该版本发布元数据）
- AndroidX Media3 1.5.1 — Apache-2.0
- FFmpegKit maintained 8.1.7 — 必须核对具体构建启用的 FFmpeg 库、编解码器与 GPL/LGPL 配置，不能仅凭 wrapper 坐标判断许可证
- Adonai jaudiotagger 2.3.15 fork — 核对 fork 源码与许可证
- CameraX 1.3.1 — Apache-2.0
- AndroidX/Jetpack、Compose、Room、WorkManager 等 — Apache-2.0；需由 Gradle 解析结果生成完整版本清单

## 移植源码

`app/src/main/java/io/legado/` 包含 Legado 移植代码。逐文件上游路径、精确 commit、版权头、许可证、修改记录尚未完整建立。保留上游版权头；补齐对应 LICENSE/NOTICE；不将其归入清风自有源码授权。

`app/src/test/resources/reader/semantic/epub2.epub` 与 `epub3.epub` 是从用户提供的 `legado-with-MD3-main.zip` 内上游语义测试夹具逐字节复制的测试资源，用于 EPUB 2/3 OPF spine、CSS、相对图片与 nav 元数据回归；保留 `licenses/Legado/LICENSE-GPL-3.0.txt` 许可文件和同目录来源说明。

## 后续台账要求

每个组件记录：`artifact | version | upstream URL | commit/Maven coordinate | license | NOTICE path | included in APK | modified | native ABI | SHA-256 | redistribution proof`。发布前应从实际 Gradle resolved dependency graph 生成 SBOM，并与 APK 内容核对。

## YunX（云析）完整功能模块（AGPL-3.0）

| 项目 | 来源/版本 | 许可证 | 集成方式 | 状态 |
|---|---|---|---|---|
| YunX Android | `https://github.com/CYQawa/YunX`；用户上传 `YunX-master.zip`；源码 versionName `1.3.1` / versionCode `15` | GNU AGPL-3.0-or-later | 完整源文件集成到 `feature-yunx` Android Library，保留 `com.yunx.app` namespace、源文件版权头及独立 Room 数据库/SharedPreferences | Round106 源码集成；需 Android 编译与设备端逐平台验收 |
| Gopeed Java bridge | `feature-yunx/libs/gopeed-classes.jar`（上游仓库随包 bridge） | 依上游声明与所含依赖许可 | 仅包含 Java API 桥接类 | 已纳入；原生 `libgojni.so` kernel 不在用户上传的 YunX 源码归档内；下载引擎页提供上游 Release/网盘来源下载、校验及导入兼容 AAR 的流程，也支持本地导入，导入成功后才可启用 Gopeed |

**功能范围（按用户上传的上游源码实际包含内容）：** 10 类网盘平台（夸克、UC、迅雷、百度、123、139 和彩云、115、光鸭、蓝奏云、蓝奏云优享版）；7 类媒体平台（社交媒体、视频与图集来源；平台明确标记的成人/受限分级作品会被阻断）；账号登录/多账号管理、链接识别、目录浏览、文件/视频/图集解析、图集批量操作、下载队列、分片并发与断点续传、暂停/继续/重试、在线预览、收藏、临时转存清理、备份/恢复、代理/下载目录/引擎配置和诊断日志等。具体平台接口可能随服务端策略变更，源码包含不等于所有在线服务当前均可用。

**Round106 本地适配：** 将 YunX 原主 Activity 作为工具箱内独立功能 Activity；通过 `YunXRuntime` 装配应用级初始化；保留原 `yunx.db`、`yunx_settings`、业务模块、解析与下载页面；修复链接 Activity-alias 在 host applicationId 下的组件启停；移除依赖独立包名的 `ArchiveProbe` / `entryMismatch` 反篡改终止路径；不把 YunX Room 任务/账号并入清风 LocalSend 或云枢局域网共享数据库；禁用上游独立 APK 更新器，内嵌模块随宿主整体升级；对平台明确标注的成人/受限分级媒体作品在产生下载 URL 前拦截。源文件修改均保留 YunX AGPL 版权头。

**凭证安全修改：** 上游该快照原版本将日常 Cookie/JWT/请求头明文存储。Round106 将账号字段、视频平台 Cookie、GitHub Token 和持久化下载请求头统一改为 Android Keystore AES-256-GCM（`yunx:v2`），采用 purpose 作为 AAD；历史明文与 v1 密文在成功读取时迁移，v1 key 只读；密钥不可用时保留原记录而不自动删除/重建密钥。此改动尚需真机验证 Keystore 失效/恢复行为。

**打包边界：** 本模块与清风其他功能共享同一 Android APK/进程及 Compose/Media3 等依赖，数据库和账号域仍隔离。由于用户已接受 AGPL-3.0，Round106 起根目录 `LICENSE` 改为 AGPL-3.0；此前清风自定义授权文本仅归档于 `licenses/Toolbox/LIMITED_LICENSE_PRE_ROUND106.txt`。第三方其他上游补充条款仍需独立遵守，不由 AGPL 替代。

## Lyrix QRC/KRC 歌词算法参考（Apache-2.0，Round166）

| 文件 | 上游 | 许可 | 移植范围 | 状态 |
|---|---|---|---|---|
| `app/src/main/java/com/toolbox/allinone/media/LyricCodec.kt` | Lyrix 0.3.x（Rust，QRC/KRC 参考实现） | Apache-2.0 | QRC 非标准 3DES 的 SBOX/置换/key schedule/加解密顺序、XML `LyricContent` 抽取；KRC 的 Base64/魔数/XOR/zlib 流程 | 已按参考逐表移植；已用真实 QQ QRC（58 行）与酷狗 KRC（63 行）样本验证，未在 Android 界面实机验收 |

`LyricCodec.kt` 文件头保留 `SPDX-License-Identifier: Apache-2.0`。本轮只移植算法结构与常量表，未复制 Lyrix 的 Rust 源文件。

## 四柱古籍与城市表（MIT + WTFPL + Public Domain，Round247）

| 本地文件 | 上游 | 许可 | 移植范围 | 状态 |
|---|---|---|---|---|
| `app/src/main/assets/bazi/classics.json` | 公开古籍《三命通会》《穷通宝鉴》，骨重/女命诗参 `chxb/chenggu`，男命诗参 `Ficere/tianji` | Public Domain + MIT | 纳音 60 条、调候 10 日干 × 12 月、日时断语 120 组、神煞/关系/十干文本；只取数据表，不含上游源码 | 已接入 `BaziCalculator` 与 `BaziScreen`；未编译 |
| `app/src/main/assets/bazi/cities.tsv` | `hkargc/paipan` | WTFPL v2 | 省/市/区县名称与经纬度，用于真太阳时经度差校正 | 已接入城市选择器；未编译 |
| `app/src/main/assets/bazi/solar_terms.tsv` | 构建期用 PyEphem 计算 | 天文事实数据 | 1899–2101 年十二节 UTC 时刻，共 2,436 行；运行时不链接 PyEphem | 已接入；未编译 |
| `app/src/main/java/com/toolbox/allinone/bazi/BaziCalculator.kt` | 清风自写 | AGPL-3.0 | 立春分年、十二节分月、JDN 日柱、五虎遁时柱、十神、五行计数、纳音/调候/日时断语查表 | 已写入；未编译 |
| `app/src/main/java/com/toolbox/allinone/ui/screens/BaziScreen.kt` | 清风自写 Compose 界面 | AGPL-3.0 | 日期/时间选择、城市搜索、真太阳时开关、四柱卡、五行条、调候与断语 | 已写入；未编译 |

许可证与来源清单：`licenses/Bazi/NOTICE.txt`，运行时副本：`app/src/main/assets/licenses/BAZI_NOTICE.txt`。`solar_terms.tsv` 的生成说明附在该 NOTICE 末尾。四柱仅作传统文化参考，不构成决策建议。

## Moodist 双耳节拍音频（MIT，Round246）

| 本地文件 | 上游 | 许可 | 移植范围 | 状态 |
|---|---|---|---|---|
| `app/src/main/assets/whitenoise/binaural/binaural-{delta,theta,alpha,beta,gamma}.wav` | `https://github.com/remvze/moodist`，`public/sounds/binaural/`；Moodist v3.1.1 | MIT | 5 段循环 WAV 原样随 APK 离线分发；未引入其 React 播放器、混音器或界面代码 | 已接入 `WhiteNoiseScreen.kt` 的「双耳节拍」分组；未编译、未真机验收 |
| `app/src/main/java/com/toolbox/allinone/ui/screens/WhiteNoiseScreen.kt` | 清风现有页面 + 新增 `BinauralPlayer` | AGPL-3.0 | 使用 `MediaPlayer` 读取 `AssetFileDescriptor` 循环播放；实时噪音仍走原 `AudioTrack` 合成分支 | 已写入；`app/build.gradle.kts` 增加 `noCompress += "wav"`，否则 `openFd` 无法读取压缩资产 |

许可证全文：`licenses/Moodist/MIT.txt`，运行时副本：`app/src/main/assets/licenses/MOODIST_MIT.txt`。上游说明双耳节拍文件由 Moodist 作者制作并以 MIT 分发；Freesound 的环境音未纳入本轮，避免额外 CC0 来源清单与体积膨胀。双耳节拍不是医疗手段，页面已加耳机提示与不适停止说明。

## 垃圾分类词库（Apache-2.0 + MIT，Round245）

| 本地文件 | 上游 | 许可 | 移植范围 | 状态 |
|---|---|---|---|---|
| `app/src/main/assets/garbage/dictionary.tsv` | 整理自 `Lee-Jp/RefuseClassification`、`rangyue624/GarbageClassificationSystem`、`WinriseF/WEB-garbage-sort`、`chriswangweb/KGData`、`BoYanZh/QQ-Group-Repeater` | Apache-2.0 + MIT | 5,593 条名称/分类码/说明；分类码 1 可回收物、2 有害垃圾、3 厨余垃圾、4 其他垃圾；删除上游注释行，按 GB/T 19095-2019 保留校订结果 | 已接入离线工具页 `GarbageSortScreen.kt`；未编译、未真机验收 |
| `app/src/main/java/com/toolbox/allinone/ui/screens/GarbageSortScreen.kt` | 清风自写 Compose 界面 | AGPL-3.0 | 搜索、四类筛选、计数、结果列表、空/错/加载态和来源说明 | 已写入；未编译 |

许可证全文与来源清单：`licenses/GarbageSort/NOTICE.txt`，运行时副本：`app/src/main/assets/licenses/GARBAGE_SORT_NOTICE.txt`。上游只提供整理后的数据，不包含其源代码；各地分类口径可能不同，界面已注明以当地官方要求为准。

## Lyrico 跨平台同曲匹配（Apache-2.0，Round244）

| 本地文件 | 上游 | 许可 | 移植范围 | 状态 |
|---|---|---|---|---|
| `app/src/main/java/com/toolbox/allinone/media/LxMusicMatching.kt` | `https://github.com/Replica0110/Lyrico`，`lyrico-app/src/main/java/com/lonx/lyrico/domain/match/MusicMatchUtils.kt`（参考时 HEAD） | Apache-2.0 | 文本噪声清洗、片段拆分、Levenshtein/字符残差/Dice 混合相似度、片段覆盖率、时长加权与搜索排名微加分；数据模型由 `SongEntity` 改为 `LxSearchItem`，并保留现场/伴奏/翻唱等版本标记拒绝 | 已写入并接入播放解析；未编译、未真机验收 |
| `app/src/main/java/com/toolbox/allinone/media/MusicPlaybackResolver.kt` | 同上 | Apache-2.0 | `chooseBest` 与网易云候选选择改用 0..1 相似度阈值 0.72；不再使用旧的 ≤55 距离式判定 | 已写入；未编译 |

许可证全文：`licenses/Lyrico/Apache-2.0.txt`，运行时副本：`app/src/main/assets/licenses/LYRICO_APACHE-2.0.txt`。上游 `MusicMatchUtils.kt` 未整体复制进构建；`LxMusicMatching.kt` 保留原有 LX 匹配实现，并新增 Lyrico 适配方法，文件头注明来源。Apache-2.0 与 AGPL-3.0 组合分发时保留版权与许可声明。

## MeloX 歌词解析与对齐逻辑（GPL-3.0）

| 本地文件 | 上游来源 | 许可证 | 修改情况 | 状态 |
|---|---|---|---|---|
| `app/src/main/java/com/toolbox/allinone/media/LyricParser.kt` | `https://github.com/youshen2/MeloX`；参考 `MeloX/Core/Lyrics/LyricParser.swift`、`LyricModels.swift`、`LyricVocalDurationEstimator.swift` | GPL-3.0-only | Swift 业务算法的 Kotlin/Android 适配；保留上游归属，不含 SwiftUI/AVFoundation 实现 | 已登记；分发前需解决根授权冲突 |

许可证全文：`licenses/MeloX/GPL-3.0.txt`。对应上游参考文件保存在 `third_party/MeloX-reference/`，供逐段溯源。未移植 MeloX 的 PV Tool 文字 PV、模板、特效、Core ML BeatNet 模型或 Apple 平台 UI；PV Tool 在上游具有独立 Non-Commercial License，不能由 GPL-3.0 替代。


## MeloX 音乐目录模型、搜索与排行榜分组参考（GPL-3.0）

| 本地文件 | 上游参考 | 本次适配内容 | 状态 |
|---|---|---|---|
| `MusicApiClient.kt` | `MeloX/Core/Models/Music/MusicModels.swift`、`MeloX/Core/Networking/NeteaseAPI.swift` | 增加独立 `MusicCatalogEntry` 强类型目录搜索；专辑/歌手/歌单解析与详情 API；Song 与目录数据不再共用主搜索页列表模型 | 已完成 Android Kotlin 适配；接口数据需真机验证；文件标记 GPL-3.0-only |
| `MusicCatalogDetailScreen.kt` | `MeloX/Features/Album/AlbumDetailView.swift`、`MeloX/Features/Artist/ArtistDetailView.swift` | 分离专辑详情、歌手主页；热门歌曲、歌手专辑列表、艺人跳转与作品播放入口 | 已完成 Compose 数据流适配；文件标记 GPL-3.0-only |
| `MusicSearchScreen.kt` | `MeloX/Features/Search/SearchDiscoveryView.swift`、`MusicModels.swift` | 独立搜索页使用 `MusicCatalogEntry` 展示目录结果；目录实体不可传入播放队列；只有单曲显示播放全部 | 已完成；文件标记 GPL-3.0-only |
| `NcmDirectClient.kt`、`MusicCatalogScreens.kt` | `MeloX/Core/Networking/NeteaseAPI.swift`、`MeloX/Features/Toplists/ToplistsView.swift` | 榜单目录保留 ToplistType 官方榜与无类型全球/特色榜；增加歌手榜 `/toplist/artist`；页面分组呈现及榜单更新/播放量/曲目数 | 已完成解析/UI 适配；取决于上游接口是否返回全量列表；`MusicCatalogScreens.kt` 标记 GPL-3.0-only |
| `MusicPlaybackResolver.kt` | `MeloX/Core/Playback/Queue/PlaybackSource.swift` | 目前仅用于对照音源元数据模型；未声称移植 MeloX 的播放解析器 | 尚未移植 |

发现页的搜索入口另保留 `OnlineSong.resultType` 兼容分流，以适配原有内嵌搜索状态；已修复目录结果的播放/下载误操作。独立搜索页已采用独立 `MusicCatalogEntry` 列表模型，不再将专辑/歌手/歌单结果放进歌曲队列模型。

## MeloX-Android 音乐增强移植（GPL-3.0，Round79）

上游：`https://github.com/lladlam/MeloX-Android`（Kotlin + Jetpack Compose + Media3，GPL-3.0；其自述为 youshen2/MeloX 的 Android 迁移版）。本轮使用用户上传的 `MeloX-Android-main.zip` 做逐文件 Kotlin 适配，不引入其 YouTube Music/Spotify/Square、Liquid Glass、AutoMix、USB 独占、LAN/DLNA 等模块。

| 本地文件 | 上游文件 | 适配内容 | 状态 |
|---|---|---|---|
| `media/MusicEqualizer.kt`、`media/MusicEqualizerSheet.kt` | `playback/MeloXEqualizerController.kt` | 10 段虚拟均衡（31 Hz–16 kHz）、预设、前级增益、按对数频率插值到设备原生频段；设置改存清风自有 SharedPreferences；UI 为清风自写 Compose | 已完成静态适配；需真机验证各输出设备（蓝牙/USB）的支持情况；文件标记 GPL-3.0-only |
| `media/MusicLyricBinding.kt` | MeloX local lyric binding 交互 | 音频 Uri 与 `.lrc` Uri 的持久绑定、优先读取、失效回退；仅按交互目标重写，未复制上游源码 | 清风自有实现；需真机验证 SAF 持久授权兼容性 |
| `media/LrcLibLyricsClient.kt` | `core/lyrics/LrcLibLyricsClient.kt`、`core/lyrics/LyricAvailability.kt` | LrcLib 逐行歌词兜底（标题清洗、带/不带时长两次查询）与“纯音乐/暂无歌词”占位识别；网络层改用清风已有的 `HttpURLConnection` 风格并增加响应体上限、LRU 缓存 | 已完成静态适配；联网行为见 `PRIVACY.md`；文件标记 GPL-3.0-only |

上游参考文件留存于 `third_party/MeloX-Android-reference/`（仅作溯源，不参与构建）。LrcLib 为第三方公开服务（`https://lrclib.net`），其服务条款与可用性不受本项目控制。许可证全文仍为 `licenses/MeloX/GPL-3.0.txt`；**根目录自定义限制性 `LICENSE` 与 GPL-3.0 的组合分发冲突仍未解决**，分发前须由权利人处理，本轮未改动根授权声明。

本次留存的上游参考源文件位于 `third_party/MeloX-reference/MeloX/`。这些 Swift 文件是逐文件审计参考，并非 Android 构建输入；Android 实际运行仍由清风工具箱 Kotlin/Compose 与 Media3 承载。

**音源链路边界：** MeloX 上游音乐服务以网易云 API 为主，并非 LX Music 的多平台 JS 音源链路。Round72 的 OkHttp 改造是清风现有 LX QuickJS transport 的安全加固，不是从 LX Music Mobile 移植的网络实现。Round74 另将播放回退链总预算、音源探测超时与 URL 探测缓存的计时基准改为 `SystemClock.elapsedRealtime()`，避免系统时间跳变破坏截止时间/TTL；这属于清风现有链路的可靠性修正，不是上游取链算法移植。`MusicUrlProbe` 与部分原生 API 请求仍有 `HttpURLConnection` 实现，尚未统一到单一请求层。LX Music Mobile 源码包已在 Round75 上传并完成上述关键路径审阅；本轮没有复制其 JS/TS 源文件，而是做 Kotlin 行为适配并记录补充条款。

**授权范围警示：** 本仓库原 `LICENSE` 是含非商业限制的自定义 Source-available 协议。GPL-3.0 不允许对 GPL 覆盖作品附加进一步限制；若本次 GPL 歌词实现与 Android 应用作为一个组合程序对外分发，不能简单地同时对整个组合程序继续施加原协议的非商业限制。当前保留原 `LICENSE` 仅作为原始自有源码历史授权记录，不代表该组合分发方案已经完成法律兼容审查。对外发布 APK/源码前，应由权利人决定是否将组合版本按 GPL-3.0 提供（这也意味着下游可按 GPL 规则商业分发），或另行取得上游作者允许不同授权的书面许可。非商业开发意图本身不会把 GPL 变成 Non-Commercial License。


## LX Music Mobile 项目边界与补充条款（Round75 行为适配；未复制上游源文件）

上游仓库：`https://github.com/lyswhut/lx-music-mobile`。本轮用户上传的源码快照为 package version `1.9.2`、versionCode `79`，归档内记录的 commit：`0669d1b6d419967822ff52ec06e50b9613bfd136`（快照日期约 2026-10-30）。实际审阅路径包括：

- `src/core/music/utils.ts`：质量选择、当前源取链失败后的同曲跨源回退、429 限流时停止盲目切源。
- `src/utils/musicSdk/index.js`：`findMusic()` 同曲检索，按标题、艺人、专辑、时长和版本标记分级匹配。
- `src/core/init/userApi/request.js`：非 2xx HTTP 响应仍返回 `statusCode` / `ok` / body，而网络层失败才 reject。
- `src/core/init/player/preloadNextMusic.ts`、`src/core/player/player.ts`：接近歌曲结束时预取下一首，优先处理稍后播放队列及随机播放候选。
- `README.md` 的“项目协议”补充条款、根 `LICENSE`。

**Round75 清风端适配文件（均为 Kotlin 独立实现/对现有代码的修改，不复制上游 JS/TS 文件）：**

| 本地文件 | 适配内容 | 状态 |
|---|---|---|
| `LxQualityPolicy.kt` | 按每个 JS 源声明的 qualitys 单独协商音质档位 | 已实现 |
| `LxMusicMatching.kt` | 标题、歌手、专辑、时长、Live/伴奏/翻唱/Remix 等版本标记联合匹配；拒绝显著不符项 | 已实现 |
| `LxRuntime.kt` | 平台 source id 别名匹配；并发取链首达返回，短窗口收集其它快速候选，取消慢源 | 已实现 |
| `LxJsEngine.kt` | HTTP 429 以 Response 交给 JS；读取 Retry-After；按 host 共享短时冷却；网络失败仍作为错误 | 已实现 |
| `MusicPlaybackResolver.kt` | 并行跨平台搜索；按同曲匹配结果回退；酷狗候选经启用的 LX JS 脚本取链，不调用不存在的原生 API | 已实现 |
| `MusicQueuePrefetcher.kt` | 已有清风进程级下一首优先补链与 Media3 队列更新；本轮对照上游策略审阅，未复制其 RN 预取模块 | 现有实现保留 |

上游技术栈是 React Native + Redux，不适合直接嵌入 Compose/Media3 单 Activity 工程。本轮未导入 React Native 运行时、LX 的 JS/TS SDK、播放器 UI、Redux store 或平台 SDK 源文件；只做了基于接口行为和算法结构的 Kotlin 实现。不要将本轮描述为“完整移植 LX Music Mobile”。

**许可证及补充条款警示：** 仓库虽然附有 Apache License 2.0，但 README 明确说明另有补充协议且冲突时补充协议优先。该补充协议要求使用保持非商业性质（8.1），并写明使用过程中产生的版权数据应由使用者在 24 小时内清除（2.1）；它还说明自定义源返回的 URL 不保证与目标歌曲完全对应。用户已说明本项目非商业用途，但非商业意图不能自动解决版权数据清理义务，也不消除与既有 MeloX GPL-3.0 代码组合分发时的授权审查问题。当前清风代码保留自己的短期 URL 缓存、播放队列和播放历史；**本轮未宣称这些持久化行为已满足 LX 补充协议 24 小时条款**。在对外分发前，应由权利人/法律顾问明确是否将这些行为纳入该补充协议适用范围，并处理存储数据的清理机制。不要仅凭 Apache-2.0 字样认定无条件兼容 GPL-3.0。

本轮仅保留上游仓库 URL、版本、commit 与审阅路径作为来源台账，不把用户上传的整份 LX 源码归档或完整上游源码树放进清风工具箱交付包。

## LX User API 行为适配（Round77；未复制上游 JS/TS 源文件）

Round77 在 Round75 的 `musicUrl` 适配基础上，增加 LX User API `lyric` / `pic` 动作，以及常用请求与字节/加密辅助接口的 Kotlin/QuickJS 桥接实现。清风侧修改文件包括 `LxJsEngine.kt`、`LxMusicResolver.kt`、`LxRuntime.kt`、`MusicApiClient.kt`、`MusicSourceStore.kt`。本轮未复制 LX 的 JS/TS 应用源文件、React Native UI、Redux store 或播放器实现。

**兼容边界：** `Buffer`/`crypto` 为常用子集，不是 Node.js 完整运行时；AES 仅覆盖本轮记录的 AES-128-CBC / AES-128-ECB，RSA 仅覆盖 X.509 公钥 NoPadding 桥接。请求层的 `formData` 目前只处理字符串字段，不支持二进制 Blob/File。依赖 Node 原生模块、完整 WebCrypto、压缩库或上述未实现 API 的脚本仍可能无法运行。请勿将此记录解释为全部 LX 音源脚本均可无差别兼容。

歌词 `lyric` 和封面 `pic` 只会调用明确声明相应 action 的脚本；旧脚本无 `actions` 声明时仅对 `musicUrl` 保持兼容。歌词会保留现有 AMLL YRC 路径并对脚本/原生接口失败执行回退；封面缓存优先，缓存为空才执行脚本 `pic`。

脚本导入限制：单脚本 2 MiB、ZIP 16 MiB、ZIP 展开总量 8 MiB、最多 64 个 ZIP 条目、ZIP 内单脚本 2 MiB。用户仍应只导入可信来源脚本；导入大小限制并不代表脚本内容已经过安全审计。

Round77 继续沿用上一节 LX Mobile README 补充条款警示、MeloX GPL-3.0 组合授权警示，以及 QuickJS native wrapper 来源/授权证明的发布阻塞状态。没有新增上游代码复制，也没有声称已解决任何上述授权问题。

## LX 取链链路行为适配（Round80；未复制上游源文件）

依据用户上传的 `lx-music-mobile-master.zip`（1.9.2，Apache-2.0 + 项目补充条款，边界见上文 Round75 小节）对照 `src/core/music/online.ts`、`core/music/utils.ts`、`core/player/player.ts` 的取链流程，仅适配行为：失败后立即切到下一个来源、记住切源成功的歌曲信息（`toggleMusicInfo`）下次优先尝试、不因单个来源拖慢而丢弃整条链。清风 Kotlin 实现为自写，未包含上游 TS/JS 代码。


## Round84 音乐链路日志与诊断补充（2026-11-07）

Round84 再次对照用户上传的 LX Music Mobile 1.9.2 中多来源取链/音质协商/429 冷却等行为，但仅对清风现有 Kotlin / QuickJS / OkHttp 链路做可观测性与取消语义增强。新增 Trace ID、日志阶段、错误分类和脱敏器均为清风工具箱自行实现；没有复制 LX Music 的 TypeScript / JavaScript 源文件或 runtime。Round84 没有改变上文关于 LX README 补充协议、24 小时版权数据清理、MeloX GPL-3.0 组合授权风险的说明，也未声称已经满足这些上游补充条款。

## LocalSend（Round95 上游源码嵌入准备）

- 项目：LocalSend `1.18.2+64`，用户提供源码快照；上游仓库：`https://github.com/localsend/localsend`。
- 许可证：Apache License 2.0；许可证全文随源码保存在 `integrations/localsend/upstream/LICENSE`。
- 本地源码：`integrations/localsend/upstream/`，包含 Flutter 应用、Rust `packages/core`、Flutter-Rust bridge、Android SAF/MethodChannel 原生桥接及测试。
- 集成状态：源码已 vendored；Android host bridge template 和 Flutter add-to-app 构建/接入脚本已准备；AAR 尚未构建，未声称已运行于 ToolboxApp。
- 分发要求：保留上游 LICENSE、版权声明与 NOTICE（如上游版本包含）；对上游修改保留可追踪差异。Apache-2.0 许可不覆盖清风工具箱自有源码。
- 权限提醒：上游 Android 清单包含 `QUERY_ALL_PACKAGES` 与 `REQUEST_INSTALL_PACKAGES` 等较宽权限；Round95 finalizer 仅在 AAR 已构建后合并，发布前仍需按目标分发渠道审查。

### Round103 ToolboxApp host modifications

Round103 adds a small MethodChannel contract (`getStartTab` / `onHostStartTab`) so the host can open LocalSend's Send or Receive tab, and hides LocalSend's browser-link upload/download entry points from the embedded tabs. These are local integration patches, not upstream features. The upstream license and copyright notices remain intact; no Apache-2.0 notice is removed.

## HivisionIDPhotos 证件照构图规则（Round251；未引入模型）

- 项目：`https://github.com/Zeyi-Lin/HivisionIDPhotos`，Apache License 2.0。
- 参考范围：`hivision/creator/photo_adjuster.py` 的构图模型——上游用 `head_measure_ratio=0.20`、`head_height_ratio=0.45`、`head_top_range=(0.12,0.10)`。Android FaceDetector 只提供人脸中点与瞳距，和上游 retinaface 人脸框口径不同，清风换算为“头高约 62%、眼线 42%、头顶留白约 10%–12%”，不直接复制上游面积比。
- 清风实现：`filetools/ImageToolbox.kt` 的 `detectFaceBox` / `cropRect`，使用 Android 平台 `FaceDetector`（RGB_565、正脸）估计人脸中点与瞳距，再按比例裁剪；没有引入 MODNet、ONNX、`hivision_modnet.onnx`、`face_detection_yunet_2023mar.onnx`，也没有实现抠图、换背景、换装或美颜。
- 排版照：`buildIdPhotoSheet()` 参考上游 `layout_calculator.py` 的 6 寸画布（1795×1205、间距 30、边距 70/50），对已裁剪的单张证件照做白底平铺，横竖两种排法取张数多者；不生成裁剪线，不做多尺寸混排。
- 行为边界：检测不到人脸时退回中心裁剪；只处理第一张图片；输出为标准证件照像素尺寸或 6 寸排版照，不改变背景。
- 许可文件：`licenses/HivisionIDPhotos/Apache-2.0.txt`、`licenses/HivisionIDPhotos/NOTICE.txt`；随 APK 的说明在 `app/src/main/assets/licenses/HIVISION_IDPHOTO_NOTICE.txt`。

## 墨澜聚合音源 2.3.0 / 2.4.0、星澜聚合音源 4.0.2（R109 起改为云端获取）

- 项目：`https://github.com/baiji6/molanyinyueyuan`，MIT License，作者白姬9527。
- 集成方式（R109 变更）：脚本不再随 APK 分发。`media/MusicCloudSources.kt` 保存云端清单与兜底地址，用户点击后按「GitHub 加速前缀 → 官方直连」逐条下载，再经 `MusicSourceStore.installRemoteScript()` 解析、写入 LX 源列表并设为主源；固定 id 保证重复获取只更新脚本。没有改写脚本，也没有把其后端地址硬编码进 Kotlin。
- 涉及的上游文件：墨澜 `墨澜音乐源v2.3.0.js` / `墨澜音乐源v2.4.0.js`（仓库 main，2.4.1 尚未发布）、星澜 `stellarwave-v4.0.2.js`（`xzh767/lxmusic-source-all`，MIT）。云端清单可改 `music-sources.json` 增删条目，无需发版。
- 分发边界：应用只保存脚本 URL 与元信息，脚本字节在运行时下载；星澜脚本内含上游作者公开的第三方共享卡密，已在其 NOTICE 与本文件如实标注，该卡密由第三方维护、可能失效。
- 运行边界：脚本仍由现有 QuickJS 运行时执行，受脚本 2 MiB 限制、网络权限与 LX API 子集限制；上游 90+ 后端、Cookie 高音质解锁和平台可用性不由清风保证。
- 许可文件：`licenses/MolanMusic/MIT.txt`、`licenses/MolanMusic/NOTICE.txt`；随 APK 的说明在 `app/src/main/assets/licenses/{MOLAN_NOTICE.txt,MOLAN_MIT.txt,MOLAN_2.4.0_NOTICE.txt,STELLARWAVE_MIT.txt,STELLARWAVE_NOTICE.txt}`（均为来源与许可说明，不含脚本字节）。

## 开源计算器小数阶乘 Gamma 近似（2026-12-17；GPL-3.0）

- 上游：`https://github.com/Darkempire78/OpenCalc`，commit `0584d61189e916a62a3b402223b35e1d7a3093db`（GitHub 星标约 1.5k），GPL-3.0。
- 参考范围：`app/src/main/java/com/darkempire78/opencalculator/calculator/Calculator.kt` 的 `factorial` / `gammaLanczos`（Lanczos 近似与小/大数阶乘边界思路）。
- 本地实现：`app/src/main/java/com/toolbox/allinone/ui/screens/calculator/CalculatorViewModel.kt` 的 `factorial` / `gammaLanczos`，改写为 Kotlin Double 版本，阶乘上限限制 170，整数阶乘仍走循环。
- 未引入：上游 Compose 界面、主题、资源、BigDecimal 引擎或任何二进制依赖。
- 许可文件：`licenses/CalcReference/GPL-3.0.txt`、`licenses/CalcReference/NOTICE.txt`；运行时副本 `app/src/main/assets/licenses/CALC_REF_GPL-3.0.txt`、`CALC_REF_NOTICE.txt`。

## 开源换算单位因子校对（2026-12-17；GPL-3.0）

- 上游：`https://github.com/sadellie/unitto`，commit `02791d63a0ad0d9866322889ae980a923e53fd82`（GitHub 星标约 760），GPL-3.0，Copyright (c) 2023-2025 Elshan Agaev。
- 参考范围：`core/data/src/commonMain/kotlin/com/sadellie/unitto/core/data/converter/collections/` 下 `Acceleration.kt`、`Force.kt`、`Torque.kt`、`FlowRate.kt` 的标准单位换算因子。
- 本地实现：`app/src/main/java/com/toolbox/allinone/ui/screens/ConverterScreen.kt` 新增加速度、力、扭矩、流量四类 UnitDef；换算为 Double 因子表。
- 未引入：上游 KBigDecimal、KMP 工程结构、Compose 界面或资源文件。
- 许可文件：`licenses/UnitReference/GPL-3.0.txt`、`licenses/UnitReference/NOTICE.txt`；运行时副本 `app/src/main/assets/licenses/UNIT_REF_GPL-3.0.txt`、`UNIT_REF_NOTICE.txt`。

## lunar-java 1.7.9（Round v38c；称骨农历换算）

- 上游：`https://github.com/6tail/lunar-java`，Maven 坐标 `cn.6tail:lunar:1.7.9`，MIT License，Copyright (c) 2018 6tail。
- 用途：`bazi/BaziCalculator.kt` 通过 `Solar.fromYmdHms(...).lunar` 将真太阳时转换农历年、月、日，供「称骨 · 袁天罡歌诀」按农历年/月/日/时四段取骨重；原始数据来自随 APK 分发的 `assets/bazi/classics.json` 中 `chenggu` 字段（开源项目 chxb/chenggu、Ficere/tianji，MIT）。
- 许可文件：`licenses/LunarJava/MIT.txt`；运行时副本 `app/src/main/assets/licenses/LUNAR_JAVA_MIT.txt`。


## 压缩、标识符与编码探测组件（Round v38d）

- **Zip4j 2.11.6**：`https://github.com/srikanth-lingala/zip4j`，Apache License 2.0。用于 `filetools/FileBrowserTools.kt` 创建 AES-256 加密 ZIP、解密并解压加密 ZIP。许可文件：`licenses/Zip4j/Apache-2.0.txt`；运行时副本：`app/src/main/assets/licenses/ZIP4J_APACHE-2.0.txt`。
- **Junrar 8.1.2**：`https://github.com/junrar/junrar`，UnRAR License（版权归 Alexander Roshal / 上游贡献者）。仅用于读取 RAR 条目列表与解压，不用于复刻 RAR 压缩算法；许可文件：`licenses/Junrar/UnRAR.txt`；运行时副本：`app/src/main/assets/licenses/JUNRAR_UNRAR.txt`。
- **uuid-creator 6.1.1**：`https://github.com/f4b6a3/uuid-creator`，MIT License，Copyright (c) Fabio Lima。用于随机工具生成 UUID v4 / v7；许可文件：`licenses/UuidCreator/MIT.txt`；运行时副本：`app/src/main/assets/licenses/UUID_CREATOR_MIT.txt`。
- **ulid-creator 5.2.4**：`https://github.com/f4b6a3/ulid-creator`，MIT License，Copyright (c) Fabio Lima。用于随机工具生成 ULID；许可文件：`licenses/UlidCreator/MIT.txt`；运行时副本：`app/src/main/assets/licenses/ULID_CREATOR_MIT.txt`。
- **juniversalchardet 2.5.1**：`https://github.com/albfernandez/juniversalchardet`，MPL-1.1 / GPL-2.0-or-later / LGPL-2.1-or-later 三选一；本项目按 LGPL-2.1-or-later 使用。用于 `filetools/FileTextDecoder.kt` 的编码探测兜底。许可文件：`licenses/JUniversalChardet/LICENSE.LGPL-2.1-or-later.txt`、`LICENSE.NOTICE.txt`；运行时副本：`app/src/main/assets/licenses/JUNIVERSALCHARDET_NOTICE.txt`。

## 十九、日月天象与 TAR/XZ 解压组件（Round v38e）

- `org.shredzone.commons:commons-suncalc:3.11`（Apache-2.0，https://github.com/shredzone/commons-suncalc ）：纯 Java 天文计算库，用于指南针页「日月天象」卡，在本地计算日出日落、民用晨昏光、太阳/月亮方位与高度、月相名称、月面照亮比例、下次月升月落与后续主要月相时间。许可副本：`licenses/SunCalc/Apache-2.0.txt`、`app/src/main/assets/licenses/SUNCALC_APACHE-2.0.txt`。
- `org.tukaani:xz:1.12`（0BSD，https://github.com/tukaani-project/xz-java ）：纯 Java XZ 解压实现，配合既有 Apache Commons Compress 为文件浏览器补全 `.tar.xz`/`.txz` 与单文件 `.xz` 解压，同时补全 `.tar`/`.tar.gz`/`.tgz` 安全解包与 `.tar*` 条目预览。许可副本：`licenses/XzForJava/COPYING.txt`、`app/src/main/assets/licenses/XZ_FOR_JAVA_0BSD.txt`。
- 两个组件均无原生库；解压沿用目录穿越校验、条目数/单文件/总解压量上限、链接条目拒绝、协程取消检查与失败回滚。

## 二十、中文拼音组件（Round v38f）

- `com.belerweb:pinyin4j:2.5.1`（BSD-2-Clause，https://github.com/belerweb/pinyin4j ）：纯 Java 中文转拼音库。文字工具新增「拼音」页，支持全拼、数字声调、声调符号、首字母四种样式，支持不分隔/空格/连字符分隔与大写开关；多音字取字典首选读音，非中文字符与换行原样保留。许可副本：`licenses/Pinyin4j/BSD-2-Clause.txt`、`app/src/main/assets/licenses/PINYIN4J_BSD-2-CLAUSE.txt`。
- 另修正日月天象布局：从指南针页迁移至天气页，直接使用当前天气城市坐标与时间，整合进「日出日落」「月相」卡片。

## 二十二、高级色彩空间组件（Round v38g）

- `com.github.ajalt.colormath:colormath:3.7.0`（MIT，https://github.com/ajalt/colormath ）：纯 Kotlin 色彩空间转换库。新增 `color/ColorSpaceConverter.kt`，在颜色工具原有 RGB/HEX/HSL/HSV/CMYK 之外补充 CIE Lab、LCH、OKLCH、XYZ 与 HCT 色彩空间数值，支持一键复制；输入通道自动钳制到 0–255，无彩色相统一归零。许可副本：`licenses/Colormath/MIT.txt`、`app/src/main/assets/licenses/COLORMATH_MIT.txt`。

## 二十三、IP 地址与子网计算组件（Round v38h）

- `com.github.seancfoley:ipaddress:5.6.2`（Apache-2.0，https://github.com/seancfoley/IPAddress ）：纯 Java 的 IPv4/IPv6 地址处理库。新增 `network/IpSubnetCalculator.kt`，支持 CIDR 与点分掩码解析、网络地址/广播地址/可用主机范围、子网掩码/反掩码、地址与可用主机计数，以及 IPv4/IPv6 常见地址类型识别；非法输入返回中文提示。许可副本：`licenses/IpAddress/Apache-2.0.txt`、`app/src/main/assets/licenses/IPADDRESS_APACHE-2.0.txt`。

## 二十四、图片扩展元数据组件（Round v38i）

- `com.drewnoakes:metadata-extractor:2.22.0`（Apache-2.0，https://github.com/drewnoakes/metadata-extractor ）：读取 JPEG/PNG 等图片的 EXIF、XMP、IPTC、ICC 与文件结构元数据。新增 `filetools/ImageMetadataExtractor.kt`，按目录整理标签、清洗空白与长度、限制展示条数；`ImageToolbox.readDetails` 读取前 16 MiB 解析扩展元数据，失败时静默降级，不影响原有尺寸与 EXIF 信息展示。
- `com.adobe.xmp:xmpcore:6.1.11`（BSD-3-Clause，随 metadata-extractor 传递引入）：用于读取 XMP 属性。许可副本：`licenses/MetadataExtractor/Apache-2.0.txt`、`licenses/XmpCore/BSD-3-Clause.txt` 及 `app/src/main/assets/licenses/` 下同名运行时文本。

## 二十五、Brotli 解压组件（Round v38j）

- `org.brotli:dec:0.1.2`（MIT，https://github.com/google/brotli ）：纯 Java 的 Brotli 解码器。`filetools/FileBrowserTools.kt` 接入 `.br` 单文件解压与 `.tar.br` 归档解压，沿用路径穿越防护、条目数/解压总量上限与失败回滚；`filetools/FileParser.kt` 支持 `.tar.br` 归档条目预览（最多 500 条）；`filetools/FileType.kt` 与 `FileBrowserScreen.kt` 识别 `.br` 为压缩包并更新解压目录名与提示。许可副本：`licenses/Brotli/MIT.txt`、`app/src/main/assets/licenses/BROTLI_MIT.txt`。

## 二十六、R62 阅读/主题/音乐体验参考（clean-room，无上游源码复制）

以下项目仅作为交互、信息层级与动效方向参考；本轮没有复制、翻译或改写其源码，也没有引入其资源文件或二进制依赖。星标数为 2026-12-21 通过 GitHub API 查询到的近似值，仅作调研记录。

- **gedoor/legado**（`https://github.com/gedoor/legado`，约 47,438★，仓库未声明许可证）：
  - 借鉴方向：阅读中心把「今日时长 → 目标进度 → 7 日趋势 → 连续天数 → 累计时长」放在同一张统计卡；阅读设置提供自动翻页间隔档位。
  - 本地实现：`reader/ReaderReadingStatsStore.kt` 自行实现按日历史（`yyyy-MM-dd=seconds` 文本编码）与连续天数计算；`reader/ReaderHubScreen.kt` 自绘 7 日柱状图；`reader/ReaderScreen.kt` 新增倒计时自动翻页与胶囊。
  - 边界：未接触或复用其页面、主题、字号/排版资源与业务代码；自动翻页直接复用清风现有 `turnReaderPage()`。
- **readest/readest**（`https://github.com/readest/readest`，约 27,546★，AGPL-3.0）：
  - 借鉴方向：阅读统计的周视图与「目标可调」信息密度；主题工作室采用套装预设卡片降低多字段组合成本。
  - 本地实现：`readingPulseStrip` 的 7 日柱图与连续天数文案；`ui/theme/ThemePacks.kt` 的 8 套主题套装（风格/配色/深浅/圆角/导航/玻璃/动效/字体）为清风原创组合与实现。
  - 边界：未复制其 Web 前端、Tauri 代码、主题 JSON、样式表或字体；不改变本项目既有许可声明。
- **RetroMusicPlayer/RetroMusicPlayer**（`https://github.com/RetroMusicPlayer/RetroMusicPlayer`，约 5,449★，GPL-3.0）：
  - 借鉴方向：迷你播放器在标题前展示播放律动条、播放/暂停图标状态过渡、进度条平滑推进。
  - 本地实现：`media/MusicMiniMotion.kt`（自研 `MiniEqualizerBars`）、`media/MediaMiniPlayer.kt` 与 `media` 目录下的暖纸音乐组件（标题/图标/进度动画）；全部由 Compose 原生 API 实现，并受 `LocalMotionEnabled` 开关保护。
  - 边界：未引入其 Kotlin/Java 源码、布局 XML、图标或音频资源。


## 二十七、R66 音频工具箱与 WebDAV 云备份参考（clean-room，无上游源码复制）

以下项目仅作为功能清单、协议方向与 FFmpeg 参数配方参考；本轮没有复制、翻译或改写其源码，也没有引入其资源文件或二进制依赖。

- **yangjie10930/EpMedia**（`https://github.com/yangjie10930/EpMedia`，MIT）：参考其音频裁剪、格式转换、压缩、变速与合并的功能组织。本地实现为 `media/audio/AudioToolkitEngine.kt` 与 `AudioToolkitScreen.kt`，直接调用工程现有 `dev.ffmpegkit-maintained:ffmpeg-kit-full:8.1.7`，未引入 EpMedia 的 FFmpeg 4.2.2 二进制或源码。
- **microshow/RxFFmpeg**（`https://github.com/microshow/RxFFmpeg`，仓库未见 LICENSE）：仅参考其音频裁剪/格式/压缩/混合的功能名与命令思路，未复制任何代码或资源，也未添加依赖。
- **thegrizzlylabs/sardine-android**（`https://github.com/thegrizzlylabs/sardine-android`，Apache-2.0）：参考 WebDAV 客户端能力方向（PROPFIND / MKCOL / PUT / GET / DELETE）。本地实现为 `data/backup/WebDavBackupManager.kt`，基于工程既有 `com.squareup.okhttp3:okhttp:4.12.0` 自行实现 WebDAV 请求与版本清理，未新增依赖、未复制 Sardine 源码。
- **nextcloud/android**（`https://github.com/nextcloud/android`，GPL-3.0）：参考版本保留与恢复时保留本机较新记录的产品思路；未复制其代码。


## 二十八、R67 图片隐写与音频扩展参考（clean-room，无上游源码复制）

- **PersonX-46/CryptX**（`https://github.com/PersonX-46/CryptX`，MIT）：参考其 JPG/PNG 图片隐写与文字提取的功能组织。本地实现为 `security/ImageStegoEngine.kt` 与 `security/ImageStegoScreen.kt`，自行实现 PNG RGB 最低位（LSB）写入、魔数/长度头、容量校验与提取，未复制其源码或资源，未新增依赖；不提供加密强度承诺。
- **yangjie10930/EpMedia**（MIT）与 **microshow/RxFFmpeg**（未见 LICENSE）：仅沿用音频倒放、淡入淡出、混音（areverse / afade / amix）的通用 FFmpeg 参数方向，音频工具箱新增操作直接由本工程现有 ffmpeg-kit 执行，未复制上游代码或资源。


## 二十九、R68 视频叠加与背景音乐参考（clean-room，无上游源码复制）

- **yangjie10930/EpMedia**（MIT）与 **microshow/RxFFmpeg**（未见 LICENSE）：参考视频文字/LOGO 水印、背景音乐混音的功能方向与 FFmpeg 滤镜组合思路。本地实现为 `media/videotools/VideoToolkitEngine.kt` 的 `TEXT` / `LOGO` / `BGM` 操作：文字先用 Android Canvas 渲染为透明 PNG 再 `overlay`，图片水印用 `scale` + `colorchannelmixer` 调透明度后 `overlay`，背景音乐用 `-stream_loop -1` + `volume` + `amix` 或替换原声；未复制其源码或资源，未新增依赖。
- **devhyper/open-video-editor**（GPL-3.0）：仅参考其对 Compose 视频编辑交互简洁性的方向；本轮水印位置/字号/透明度与背景音乐面板为自研 Compose 实现，未复制其代码。


## 三十、R69 上游源码直移（含完整许可证副本）

本轮按用户要求直接复制上游源码而非 clean-room 自研；两个上游均与本项目 AGPL-3.0 兼容，保留原始版权与许可证文本。

- **T8RIN/ImageToolbox**（`https://github.com/T8RIN/ImageToolbox`，Apache License 2.0，Copyright (c) 2026 T8RIN (Malik Mukhametzyanov)）：
  - 直接复制文件：`lib/ascii/src/main/java/com/t8rin/ascii/ASCIIConverter.kt` → 本工程 `app/src/main/java/com/t8rin/ascii/ASCIIConverter.kt`，保留包名、原许可头与全部算法（字符梯度、`convertToAscii`、`convertToAsciiBitmap`、`AsciiMapper`、`Gradient`）。
  - 本地新增：`media/AsciiArtScreen.kt`（仅做选图、参数、预览、TXT/PNG 导出与 1200px 采样保护，不重写转换算法）；`Media` 路由 `tool_ascii` 与工具中心入口。
  - 许可副本：`licenses/ImageToolbox-Apache-2.0.txt`、`app/src/main/assets/licenses/IMAGETOOLBOX_APACHE-2.0.txt`；未引入 ImageToolbox 其他模块、Gradle 插件或资源。
- **PersonX-46/CryptX**（`https://github.com/PersonX-46/CryptX`，MIT License，Copyright (c) 2024 PersonX）：
  - 直接复制文件：`cryptography/src/main/java/com/example/cryptography/utils/SteganographyUtils.kt` → 本工程 `app/src/main/java/com/example/cryptography/utils/SteganographyUtils.kt`，保留原包名、上游蓝通道 LSB 格式与主要实现。
  - 为可在真机安全使用做三处标注修改（QF-PORT-FIX 1–3）：`canEmbed` 去掉容量重复除以 8；`extractFileFromImage` 增加头长度/容量校验避免普通图片触发负数数组或 OOM；提取改为逐位读取而不把整图所有位装箱为 `List<Int>`。写入字节布局与上游一致。
  - 本地新增：`security/FileStegoScreen.kt`（任意文件选择、容量显示、封面选图、PNG 导出与提取保存）；路由 `file_stego` 与工具中心入口。
  - 许可副本：`licenses/CryptX-MIT.txt`、`app/src/main/assets/licenses/CRYPTX_MIT.txt`；未引入 CryptX 其他源码、Compose 主题或资源。


## 三十一、R70 上游源码直移（沿用许可证副本，含适配说明）

本轮继续按用户要求直接复制上游源码，不重写核心算法；两个上游均与本项目 AGPL-3.0 兼容，许可证副本沿用 R69 已放入 `licenses/` 与 `app/src/main/assets/licenses/` 的文件。

- **PersonX-46/CryptX**（`https://github.com/PersonX-46/CryptX`，MIT License，Copyright (c) 2024 PersonX）：
  - 原样复制文件：`cryptography/src/main/java/com/example/cryptography/signature/KeyLoader.kt`、`Signer.kt`、`Verifier.kt` → 本工程 `app/src/main/java/com/example/cryptography/signature/`（三个文件与上游逐字节一致，未修改）。
  - 提供能力：RSA-4096 密钥对生成、PKCS#8 私钥 PEM 编码/加载、X.509 公钥 PEM 编码/加载、`SHA256withRSA` 流式 `signFile()` / `verifyFile()`。
  - 本地新增：`security/FileSignatureScreen.kt`（仅做 SAF 选文件、导入 PEM、cacheDir 临时 File 中转并在操作后删除、`.sig`/PEM 保存、Base64 复制与结果展示；上限 512MB 的大文件保护）。算法、PEM 格式与签名算法均未改写。
  - 许可副本：`licenses/CryptX-MIT.txt`、`app/src/main/assets/licenses/CRYPTX_MIT.txt`。
- **T8RIN/ImageToolbox**（`https://github.com/T8RIN/ImageToolbox`，Apache License 2.0，Copyright (c) 2026 T8RIN (Malik Mukhametzyanov)）：
  - 移植文件：`feature/image-splitting/src/main/java/com/t8rin/imagetoolbox/image_splitting/domain/SplitParams.kt` → `app/src/main/java/com/t8rin/imagetoolbox/image_splitting/domain/SplitParams.kt`；`.../data/AndroidImageSplitter.kt` → `app/src/main/java/com/t8rin/imagetoolbox/image_splitting/data/AndroidImageSplitter.kt`。保留原许可头与包名；`withAspectRatio()`、`calculatePartSizes()` 与切格循环保持上游逻辑。
  - 必要适配（文件头已注明）：`ImageFormat/Quality` 枚举替换为无依赖的本地 `SplitFormat`（PNG/JPEG）与 `quality: Int`；去掉上游 `ImageGetter`/`ShareProvider` 缓存与分享依赖，`split()` 直接返回 `List<Bitmap>` 供本工程 SAF 保存；未改写切分与尺寸算法。
  - 本地新增：`media/ImageSplitScreen.kt`（选图、1–10 行列、预设、自定义占比校验、宽高比推算、网格分线预览、PNG/JPG 质量与 `OpenDocumentTree` 文件夹保存）；路由 `tool_image_split` 与工具中心入口。
  - 许可副本：`licenses/ImageToolbox-Apache-2.0.txt`、`app/src/main/assets/licenses/IMAGETOOLBOX_APACHE-2.0.txt`。


## 三十二、R71 上游源码直移（ImageToolbox，沿用许可证副本）

本轮继续按用户要求直接移植上游源码，不重写核心算法；沿用 R69 放入 `licenses/ImageToolbox-Apache-2.0.txt` 与 `app/src/main/assets/licenses/IMAGETOOLBOX_APACHE-2.0.txt` 的许可证副本。

- **T8RIN/ImageToolbox**（`https://github.com/T8RIN/ImageToolbox`，Apache License 2.0，Copyright (c) 2026 T8RIN (Malik Mukhametzyanov)）：
  - 截图套壳：
    - 原样复制 `feature/screenshot-framing/src/main/java/com/t8rin/imagetoolbox/feature/screenshot_framing/presentation/components/ScreenshotFramingBitmapRenderer.kt` → 本工程同包路径（逐字节一致，保留原许可头）；渐变、圆角裁切、阴影反选裁剪、画布比例扩展、最大像素/内存自适应缩放逻辑未改写。
    - 移植 `core/ui/.../palette_selection/GradientBackgroundPreset.kt` 的 30 套预设颜色与枚举名（`@StringRes` 标题改为中文本地化字段 `title`）；移植 `core/domain/.../DomainAspectRatio.kt` 为 `FramingAspectRatio`（Free/Original/Custom/Numeric 与 value 语义一致）；`ScreenshotFramingParams.kt` 保留上游字段名与默认值，去掉未使用的 `outputFormat` 字段。
    - 本地新增 `media/ScreenshotFrameScreen.kt`（选图、预设/自定义颜色、渐变/纯色、留白/圆角/阴影、比例、实时预览与 PNG/JPG 保存）。
  - 图片切割合并：
    - 原样复制 `feature/image-cutting/src/main/java/com/t8rin/imagetoolbox/image_cutting/domain/CutParams.kt` → `app/src/main/java/com/t8rin/imagetoolbox/image_cutting/domain/CutParams.kt`（逐字节一致）。
    - 移植 `feature/image-cutting/.../data/AndroidImageCutter.kt` → `com.t8rin.imagetoolbox.image_cutting.data.AndroidImageCutter`：保留 `cutAndMerge()`、`toCutBounds()`、`cutRanges()` 与行列重组绘制循环；去掉 Hilt `@Inject` / `ImageGetter` / `DispatchersHolder` 接线，改为直接接收 `Bitmap`；`safeConfig` 替换为非 HARDWARE 位图配置回退，名称解构改写为 `.first/.second` 以适配本工程 Kotlin 语言版本（文件头已注明）。
    - 本地新增 `media/ImageCutScreen.kt`（选图、垂直/水平区间滑块、去中段/反选、1/3 快捷区间、实时预览与 PNG/JPG 保存）。
  - 许可副本：`licenses/ImageToolbox-Apache-2.0.txt`、`app/src/main/assets/licenses/IMAGETOOLBOX_APACHE-2.0.txt`。


## 三十三、R72 上游源码直移（ImageToolbox，沿用许可证副本）与 AndroidX ExifInterface

本轮继续按用户要求直接复制上游源码，不重写核心算法；沿用 R69 放入 `licenses/ImageToolbox-Apache-2.0.txt` 与 `app/src/main/assets/licenses/IMAGETOOLBOX_APACHE-2.0.txt` 的许可证副本。

- **T8RIN/ImageToolbox**（`https://github.com/T8RIN/ImageToolbox`，Apache License 2.0，Copyright (c) 2026 T8RIN (Malik Mukhametzyanov)）：
  - 图片对比：
    - 原样复制 `feature/compare/src/main/java/com/t8rin/imagetoolbox/feature/compare/domain/CompareAnimationParams.kt` → `app/src/main/java/com/t8rin/imagetoolbox/feature/compare/domain/CompareAnimationParams.kt`（逐字节一致，保留原许可头）；`durationMillis`、`positionAt()`、`frames()`、`sizes`、`outputSize()` 未改写。
    - 原样复制 `feature/compare/src/main/java/com/t8rin/imagetoolbox/feature/compare/data/CompareAnimationRenderer.kt` → `app/src/main/java/com/t8rin/imagetoolbox/feature/compare/data/CompareAnimationRenderer.kt`（逐字节一致，保留原许可头）；白底、前后图 fitRect 缩放、四角标签、分界线与 `frameBounds()` 逻辑未改写。
    - 本地新增 `media/ImageCompareScreen.kt`（双图选择/交换、画布拖动与滑块手动擦除、按 `positionAt()` 的自动 A/B 动画、左右/上下分界、标签开关、按 `outputSize()` 导出 PNG/JPG 当前对比帧）；上游依赖 t8rin GifEncoder 的 `CompareAnimationEncoder.writeGif()` 未移植。
  - 音频封面提取：
    - 原样复制 `feature/audio-cover-extractor/src/main/java/com/t8rin/imagetoolbox/feature/audio_cover_extractor/domain/model/AudioCoverResult.kt` → 本工程同包路径（逐字节一致）。
    - 适配 `.../data/AndroidAudioCoverRetriever.kt`：保留 `MediaMetadataRetriever.setDataSource(context, uri)` → `embeddedPicture ?: frameAtTime` 的核心取图流程；去掉 Hilt `@Inject`、`ImageGetter`、`ImageCompressor`、`ShareProvider`、`ResourceManager` 接线，改为直接 `BitmapFactory.decodeByteArray` 解码并写成 `cacheDir/qf_audio_cover_*.png`，把文件绝对路径放入原样的 `AudioCoverResult.Success(coverUri)`；文件头已注明适配范围。
    - 本地新增 `media/AudioCoverScreen.kt`（SAF 选音频、读取内嵌封面、预览、另存无损 PNG、离开或切换音频时清理缓存文件）。
  - 许可副本：`licenses/ImageToolbox-Apache-2.0.txt`、`app/src/main/assets/licenses/IMAGETOOLBOX_APACHE-2.0.txt`。
- **AndroidX ExifInterface**（`https://github.com/androidx/androidx`，Apache License 2.0）：`androidx.exifinterface:exifinterface:1.4.2` 为工程已有依赖，本轮未新增；新增 `security/ExifCleanScreen.kt` 仅调用其 `ExifInterface` 公开 API 读取/清除标准 EXIF 标签（GPS、设备、镜头、序列号、软件、作者、版权等）并展示拍摄参数，未复制其源码。


## 三十四、R73 上游源码直移（ImageToolbox）与 4 个 Apache-2.0 Maven 库

沿用 `licenses/ImageToolbox-Apache-2.0.txt` 与 `app/src/main/assets/licenses/IMAGETOOLBOX_APACHE-2.0.txt` 许可副本。

- **T8RIN/ImageToolbox**（`https://github.com/T8RIN/ImageToolbox`，Apache License 2.0，Copyright (c) 2026 T8RIN (Malik Mukhametzyanov)）：
  - 渐变生成器：复制 `core/domain/model/GradientType.kt`、`IntegerSize.kt`，`feature/gradient-maker/.../{GradientState,GradientMaker,GradientType,MeshGradientState,AndroidGradientMaker}.kt` 与 `presentation/components/UiGradientState.kt`；`AndroidGradientMaker` 去掉 Hilt/调度器接线改为 `object` 直接绘制，Kotlin 2.5 name-based destructuring 改为位置解构；新增 `core/data/utils/QfBitmapCompat.kt` 替代 coil3 BitmapUtils；新增 `media/GradientMakerScreen.kt`。
  - 马赛克拼图：复制 `feature/photomosaic/.../{AdaptiveTileLayout,PhotomosaicMaker,PhotomosaicParams,TileMatcher}.kt`；`AndroidPhotomosaicMaker.kt` 去掉 Hilt/调度器接线并新增 `create(target, tileImages, params, preview, onProgress)`；新增 `media/PhotomosaicScreen.kt`。
  - 图片堆叠：复制 `feature/image-stacking/.../{StackImage,StackingParams}.kt`，以及 `core/domain/image/model/BlendingMode.kt`、`core/domain/model/Position.kt`、`core/data/image/utils/{BlendingModeExt,CanvasUtils}.kt`；`AndroidImageStacker.kt` 去掉 Hilt/ImageGetter/ImageScaler，改为直接接收 Bitmap 映射并用原生缩放实现 6 种 Scale；新增 `media/ImageStackingScreen.kt`。
  - 快捷磁贴：参考 `feature/quick-tiles/.../{QuickTile,Tiles,TileAction}.kt` 的 `TileService` + `startActivityAndCollapse` 结构，新增 `service/QfQuickTileService.kt` 4 个磁贴适配 Android 14+ PendingIntent 与旧版 Intent 两种重载；未复制上游源码。
- **com.googlecode.libphonenumber:libphonenumber:9.0.46**（Apache-2.0，`https://github.com/google/libphonenumber`）：`texttools/PhoneNumberScreen.kt` 调用其公开解析/格式化 API，未复制源码。
- **org.dmfs:lib-recur:0.16.1**（Apache-2.0，`https://github.com/dmfs/lib-recur`）：`texttools/RecurRuleScreen.kt` 调用 `RecurrenceRule`/`DateTime` 展开 RRULE，未复制源码。
- **net.dankito.readability4j:readability4j:1.0.8**（Apache-2.0，`https://github.com/dankito/Readability4J`）：`texttools/ReadabilityScreen.kt` 调用 `Readability4J.parse()`；Gradle 排除 `slf4j-api` 沿用工程本地副本，未复制源码。
- **dev.snipme:highlights-jvm:1.0.0**（Apache-2.0，`https://github.com/SnipMeDev/Highlights`）：`texttools/CodeHighlightScreen.kt` 调用 `Highlights.Builder` 并映射 Compose `AnnotatedString`；Gradle 排除 `kotlinx-coroutines-core-jvm`，未复制源码。


## 三十五、R74 上游源码直移（ImageToolbox 拼图库 / 水印模块 + androidwm）

- **T8RIN/ImageToolbox**（`https://github.com/T8RIN/ImageToolbox`，Apache License 2.0，Copyright (c) 2026 T8RIN (Malik Mukhametzyanov)）：
  - 模板拼图：原样复制 `lib/collages/src/main/java/com/t8rin/collages/**`（49 个 Kotlin 文件，保留原包名、许可头与算法实现）；复现 `build-logic/.../PackCollagesTask.kt` 的 `layouts_*.xz` 分组资源打包格式；仅适配 `CollageConstants`（去 coil3）、`ImageDecoder`（BitmapFactory + LruCache + EXIF 方向）、`FrameImageView`（AppCompatImageView → ImageView）与 Kotlin 2.4 位置解构。新增本工程页面 `media/CollageMakerScreen.kt`。
  - 图片数字水印：原样复制 `feature/watermarking/.../domain/{WatermarkParams,HiddenWatermark,WatermarkApplier}.kt`（`WatermarkParams` 的 `FontType?` 替换为 `Typeface?`）；适配 `data/QfWatermarkApplier.kt` 去掉 Hilt/ImageGetter/ImageShareProvider/RoundedCorners；新增本工程页面 `media/WatermarkStudioScreen.kt`。
  - 许可副本：`licenses/ImageToolbox-Apache-2.0.txt`、`app/src/main/assets/licenses/IMAGETOOLBOX_APACHE-2.0.txt`。
- **androidwm 9.0.0**（`https://github.com/T8RIN/ImageToolboxLibs`，Apache License 2.0；上游来自 `https://github.com/huangyz0918/AndroidWM`）：
  - 本地 AAR `app/libs/androidwm-9.0.0-qf.aar` 来自 JitPack `com.github.T8RIN.ImageToolboxLibs:androidwm:9.0.0`，仅修改 `META-INF/com/android/build/gradle/aar-metadata.properties`（`minCompileSdk=37 → 29`、`coreLibraryDesugaringEnabled=true → false`）以适配本工程 compileSdk 36；未修改其 classes.jar 或 `libWatermark.so`。
  - 许可副本：`licenses/ANDROIDWM_APACHE-2.0.txt`、`app/src/main/assets/licenses/ANDROIDWM_APACHE-2.0.txt`。
- **FFmpeg ebur128 滤镜（libebur128）**：音频响度计仅通过工程已有 `ffmpeg-kit-full` 调用 `ebur128` 滤镜并解析输出，未新增或复制原生库；FFmpeg 许可沿用工程既有说明。

## 三十六、R75 开源数据、Maven 库直用与 UI/权限增强

本轮的离线词库/笔顺资产来自公开数据集，许可副本见 `licenses/` 与 `app/src/main/assets/licenses/`。

- **ECDICT**（`https://github.com/skywind3000/ECDICT`，MIT License）：裁剪整理为 `assets/dict/offline_dict.db.gz` 的 `en` 表 38,243 条常用英汉词条（word/phonetic/translation/definition/tag/exchange）。许可：`ECDICT_MIT.txt`。
- **chinese-xinhua**（`https://github.com/pwxcoo/chinese-xinhua`，MIT License）：`hanzi` 表 14,810 汉字（去重）、`idiom` 表 30,895 成语、`xiehouyu` 表 14,031 歇后语（原始 14,032 去重）。许可：`CHINESE_XINHUA_MIT.txt`。
- **chinese-dictionary**（`https://github.com/DoubleLabyrinth/chinese-dictionary` 数据方向，MIT License）：`ci` 表 304,228 词语（`word.json` 去重整理，含现代常用词与古汉语词）。许可：`CHINESE_DICTIONARY_MIT.txt`。
- **hanzi-writer-data**（`https://github.com/chanind/hanzi-writer-data`，Arphic Public License）：内置 3500 常用字 `strokes` / `medians` JSON，打包为 `assets/hanzi/strokes_3500.zip`；非常用字按需从上游 raw 地址拉取并只缓存到应用私有目录。许可：`ARPHIC_PUBLIC_LICENSE.txt`。
- **gchq/CyberChef**（`https://github.com/gchq/CyberChef`，Apache License 2.0）：`texttools/CyberRecipeEngine.kt` 与 `CyberRecipeScreen.kt` 参考其 Recipe 链式配方交互与算子分类，全部算法用 Kotlin 原生重写，未复制上游 JS 源码、未内嵌 WebView。许可：`CYBERCHEF_APACHE-2.0.txt`。
- **io.github.kyant0:backdrop:1.0.6**（`https://github.com/Kyant0/Backdrop`，Apache License 2.0）：直接依赖 Maven Central，`ui/LiquidCapsuleNav.kt` 调用 `rememberLayerBackdrop` / `layerBackdrop` / `drawBackdrop` / `blur` / `Highlight.Default`；`ui/MainScreen.kt` 登记内容层。该版本 minCompileSdk=36。许可：`BACKDROP_APACHE-2.0.txt`。
- **top.yukonga.miuix.kmp:miuix-*:0.9.3**（`https://github.com/compose-miuix-ui/miuix`，Apache License 2.0）：上游 AAR `minCompileSdk=37`，本工程 `compileSdk=36`，仅将 `aar-metadata.properties` 的 `minCompileSdk` 改为 29、并将 `miuix-blur` 的 `AndroidManifest.xml` 中 `minSdkVersion` 33 改为 29 后以本地 AAR 引入（`app/libs/miuix-{squircle,shader,core,ui,preference,icons,blur}-0.9.3-qf.aar`，classes.jar 与上游逐字节一致，类代码未改）。R75 起 `ToolsScreen.kt` 调用 `squircleSurface` / `squircleBorder`；2026-12-31 补齐 0.9.3 全库模块（miuix-ui 核心组件、miuix-core、miuix-preference、miuix-icons、miuix-blur），本地 AAR 不带 POM 传递依赖，按 miuix-ui POM 手工补 `androidx.navigationevent:navigationevent-compose:1.1.2`（Apache-2.0）与 `com.materialkolor:material-color-utilities:4.1.1`（Apache-2.0，materialkolor）。未装 miuix-navigation3-ui（需 androidx.navigation3，本工程未用）。许可：`MIUIX_APACHE-2.0.txt`。
- **com.github.getActivity:XXPermissions:28.3**（`https://github.com/getActivity/XXPermissions`，Apache License 2.0）：JitPack 直接依赖；`core/permission/PermissionGate.kt` 调用 `XXPermissions.with().permissions().request()`、`OnPermissionCallback`、`PermissionLists` 与 `isDoNotAskAgainPermissions()`，未复制源码。许可：`XXPERMISSIONS_APACHE-2.0.txt`。
- **org.jmdns:jmdns:3.6.3**（`https://github.com/jmdns/jmdns`，Apache License 2.0）：Maven Central 直接依赖（排除 `org.slf4j:slf4j-api` 沿用工程 2.0.13）；`network/NetworkDiscoveryScreen.kt` 调用 `JmDNS.create/registerService/addServiceListener/list`、`ServiceInfo` 与 `ServiceListener`，未复制源码。许可：`JMDNS_APACHE-2.0.txt`。
- **com.github.iamjosephmj:flinger:2.1.0**（`https://github.com/iamjosephmj/flinger`，MIT License）：JitPack 直接依赖（排除 appcompat/material 传递依赖）；`ToolsScreen.kt`、`MemoScreen.kt` 调用 `FlingPresets.smooth()`，未复制源码。许可：`FLINGER_MIT.txt`。
- **com.mikepenz:multiplatform-markdown-renderer-m3:0.40.2**（`https://github.com/mikepenz/multiplatform-markdown-renderer`，Apache License 2.0）：Maven Central 直接依赖（0.43+/0.46 需 compileSdk 37，故用 0.40.2）；`MemoScreen.kt` 调用 `com.mikepenz.markdown.m3.Markdown`，未复制源码。许可：`MARKDOWN_RENDERER_APACHE-2.0.txt`。

## 三十七、R76 开源库直用（开源清单 A 组 #33 / #36 / #37 / #38 / #40 / #41）

本轮全部为 Maven 直接依赖公开 API（未复制上游源码，未修改上游类文件）。许可副本同时放在 `licenses/` 与 `app/src/main/assets/licenses/`。

### 新增工具
- **org.snakeyaml:snakeyaml-engine:2.10**（`https://bitbucket.org/snakeyaml/snakeyaml-engine`，Apache License 2.0）：`texttools/YamlEngine.kt` 调用 `Load` / `Dump` 实现 YAML 1.2 解析、YAML ↔ JSON 互转、重复键检测、别名/码点上限与统计；`texttools/YamlToolScreen.kt` 提供服务页面。许可：`SNAKEYAML_ENGINE_APACHE-2.0.txt`。
- **org.nanohttpd:nanohttpd:2.3.1**（`https://github.com/NanoHttpd/nanohttpd`，BSD-3-Clause）：`network/QfHttpFileServer.kt` 继承 `NanoHTTPD` 并重写 `serve(IHTTPSession)`，用 SAF 授权目录提供目录浏览、下载、可选 PUT 上传与路径穿越拦截；`network/HttpFileServerScreen.kt` 负责选择目录、端口/上传开关、启停与访问日志；`network/LocalAddress.kt` 复用于局域网 IPv4 选择。许可：`NANOHTTPD_BSD-3-CLAUSE.txt`。
- **org.bitlet:weupnp:0.1.4**（`https://github.com/bitletorg/weupnp`，LGPL-2.1-or-later）：`network/UpnpPortMapper.kt` 封装 `GatewayDiscover` / `GatewayDevice` 发现网关、外网 IP、映射枚举与增删；`network/UpnpPortMappingScreen.kt` 提供发现、添加/删除表单与确认弹窗。许可：`WEUPNP_LGPL-2.1.txt`。

### 功能增强
- **dnsjava:dnsjava:3.6.5**（`https://github.com/dnsjava/dnsjava`，BSD-3-Clause；Gradle 排除 `org.slf4j:slf4j-api`，复用工程 2.0.13）：`network/DnsLookup.kt` 调用 `Lookup` / `SimpleResolver` / `ReverseMap` 支持 A/AAAA/MX/TXT/NS/CNAME/SOA/SRV/CAA/PTR 与自定义解析器；`ui/screens/NetworkDiagnosticsScreen.kt` 新增记录类型与解析器 chips 及 `DnsResultCard`。许可：`DNSJAVA_BSD-3-CLAUSE.txt`。
- **net.objecthunter:exp4j:0.4.8**（`https://github.com/fasseg/exp4j`，Apache License 2.0）：`ui/screens/calculator/CalculatorViewModel.kt` 的 `ExpressionParser` 改为 `ExpressionBuilder` + 自定义 `ExpFunction`（含角度制三角、阶乘、平方/立方/倒数、`xʸ`）；`CalculatorScreen.kt` 科学函数加入 `xʸ` 并挂载 `StatisticsCard()`。许可：`EXP4J_APACHE-2.0.txt`。
- **org.apache.commons:commons-math3:3.6.1**（`https://commons.apache.org/proper/commons-math/`，Apache License 2.0）：`ui/screens/calculator/StatisticsEngine.kt` 调用 `DescriptiveStatistics` 与 `SimpleRegression` 计算均值/中位数/方差/标准差/四分位/极值及成对数据线性回归；`StatisticsCard.kt` 展示输入与结果。许可：`COMMONS_MATH3_APACHE-2.0.txt`。
- **javax.measure:unit-api:2.2** 与 **tech.units:indriya:2.2.4**（`https://github.com/unitsofmeasurement/unit-api`、`https://github.com/unitsofmeasurement/indriya`，BSD-3-Clause；Indriya 排除 `javax.xml.bind:jaxb-api` 与 `jakarta.inject:jakarta.inject-api`，传递依赖 `uom-lib-common:2.2`）：`units/IndriyaCatalog.kt` 用 `UnitConverter` 扩展 18 个 SI 类别、67 个单位；`ui/screens/ConverterScreen.kt` 合并原 19 类/113 单位后共 37 类/180 项。许可：`UNIT_API_BSD-3-CLAUSE.txt`、`INDRIYA_BSD-3-CLAUSE.txt`、`UOM_LIB_COMMON_BSD-3-CLAUSE.txt`。

## 三十八、R77 开源库直用（开源清单剩余 B/C/D/E 组 #34 / #35 / #39 / #42 / #43 / #44 / #45 / #46）

本轮全部为 Maven 直接依赖公开 API（未复制上游源码，未修改上游类文件）。许可副本同时放在 `licenses/` 与 `app/src/main/assets/licenses/`。按用户约束未运行 Gradle 编译/打包。

### 新增工具
- **com.hierynomus:smbj:0.15.0**（`https://github.com/hierynomus/smbj`，Apache License 2.0；Gradle 排除 `org.slf4j:slf4j-api`，复用工程 2.0.13）：`remotefs/SmbBrowserEngine.kt` 调用 `SMBClient` / `Session.authenticate` / `DiskShare.list` / `openFile` 实现 SMB2/SMB3 共享目录浏览与 UTF-8 文本预览（128KB 上限），`remotefs/SmbBrowserScreen.kt` + `RemoteFileBrowserScreen.kt` 提供服务页面。传递依赖：bcprov-jdk18on、mbassador、asn-one、slf4j-api（排除）。许可：`SMBJ_APACHE-2.0.txt`。
- **com.github.mwiede:jsch:2.28.8**（`https://github.com/mwiede/jsch`，ISC / Revised BSD License）：`remotefs/SftpBrowserEngine.kt` 调用 `JSch.getSession` / `openChannel("sftp")` / `ChannelSftp.ls` / `get` 实现 SFTP 目录浏览与文本预览（128KB 上限），不执行 Shell、不写远程文件；`remotefs/SftpBrowserScreen.kt` 提供服务页面。许可：`JSCH_ISC.txt`。
- **org.apache.poi:poi:6.0.0** 与 **org.apache.poi:poi-scratchpad:6.0.0**（`https://poi.apache.org/`，Apache License 2.0；未引入 `poi-ooxml`）：`filetools/OfficeLegacyEngine.kt` 调用 `HSSFWorkbook`（.xls）、`WordExtractor`（.doc）、`HSLFSlideShow` + `HSLFTextParagraph.getText`（.ppt）读取旧版二进制 Office，`csvToXls` 生成 BIFF8 .xls；`filetools/OfficeLegacyScreen.kt` 提供 SAF 选文件/导出。传递依赖：commons-codec、commons-collections4、commons-io、commons-math3、log4j-api、SparseBitSet 等。许可：`APACHE_POI_APACHE-2.0.txt`。
- **com.kizitonwose.calendar:compose:2.10.1**（`https://github.com/kizitonwose/Calendar`，MIT License）：`ui/screens/KizitonwoseCalendarScreen.kt` 调用 `HorizontalCalendar` / `rememberCalendarState` 实现分页月历，并复用既有 `LunarCalendar` 展示农历/节气/节日。许可：`KIZITONWOSE_CALENDAR_MIT.txt`。
- **com.mocharealm.accompanist:lyrics-core:0.4.5** 与 **com.mocharealm.accompanist:lyrics-ui:1.0.19**（`https://mocharealm.com/open-source`，Apache License 2.0；上游所列 2.0.0-rc.4 需 compileSdk 37，故锁定 1.0.19 + 0.4.5；未引入 gaze-capsule）：`media/MochaLyricsCodec.kt` 调用 `AutoParser().parse` 输出 `SyncedLyrics` 并映射为 `LyricLine/LyricWord`，`LyricParser.parseAny` 在其结果为空时回退；`media/LyricsStudioScreen.kt` 调用 `KaraokeLyricsView` 做逐字预览。许可：`MOCHAREALM_LYRICS_APACHE-2.0.txt`。
- **org.luaj:luaj-jse:3.0.1**（`https://github.com/luaj/luaj`，MIT License）：`texttools/LuaScriptEngine.kt` 调用 `Globals` / `JseBaseLib` / `Bit32Lib` / `TableLib` / `StringLib` / `CoroutineLib` / `JseMathLib` 沙箱运行 Lua 5.2，未安装 io/os/package/luajava；`texttools/LuaScriptScreen.kt` 提供示例与运行输出。许可：`LUAJ_MIT.txt`。

### 功能增强
- **sh.calvin.reorderable:reorderable:3.1.0**（`https://github.com/Calvin-LL/Reorderable`，Apache License 2.0）：`ui/screens/QuickToolPickerScreen.kt` 调用 `rememberReorderableLazyListState`、`ReorderableItem`、`Modifier.draggableHandle()` 实现快捷入口长按拖动排序，保留 ↑↓ 微调。许可：`REORDERABLE_APACHE-2.0.txt`。
- **com.patrykandpatrick.vico:compose:3.2.3**（`https://github.com/patrykandpatrick/vico`，Apache License 2.0；上游所列 3.3.1 需 compileSdk 37，故锁定 3.2.3）：`reader/ReaderHubScreen.kt` 的 `ReadingPulseStrip` 调用 `CartesianChartHost` / `CartesianChartModelProducer` / `rememberLineCartesianLayer` / `LineCartesianLayer.rememberLine` / `VerticalAxis.rememberStart` / `HorizontalAxis.rememberBottom` / `ProvideVicoTheme` 绘制 7 日阅读趋势折线图。许可：`VICO_APACHE-2.0.txt`。
- **me.saket.telephoto:zoomable:0.19.0** 与 **me.saket.telephoto:zoomable-image:0.19.0**（`https://github.com/saket/telephoto`，Apache License 2.0；工程为 Coil 2.7.0，不引入 `zoomable-image-coil3`）：`imageviewer/ImageViewerScreen.kt` 调用 `rememberZoomableState(ZoomSpec(...))`、`Modifier.zoomable`、`resetZoom` 替换原 `net.engawapg.lib:zoomable:1.6.1`（该依赖已移除）。许可：`TELEPHOTO_APACHE-2.0.txt`。

## 三十九、R78 生活功能离线实现（离线菜谱来自 HowToCook）

本轮按公开生活功能清单与旧版资料，在清风既有架构中重新实现可离线运行的本地生活工具，未引入新 Maven 依赖（黄历/万年历复用工程既有 `cn.6tail:lunar:1.7.9`，许可见前文 lunar-java 条目）。按用户约束未运行 Gradle 编译/打包。

### 数据与参考
- **Anduin2017/HowToCook**（`https://github.com/Anduin2017/HowToCook`，Unlicense / Public Domain）：`app/src/main/assets/life/howtocook_recipes.json`（374 条，476,292 字节）由上游 `dishes/**/*.md` 离线解析整理为 `title/category/desc/difficulty/calories/ingredients/steps` 紧凑 JSON，剔除模板菜谱并清理 HTML 注释与 Markdown 标记；许可副本 `licenses/HOWTOCOOK_UNLICENSE.txt` 与 `app/src/main/assets/licenses/HOWTOCOOK_UNLICENSE.txt`。菜谱页 `life/RecipeScreen.kt` 通过 assets 读取，全程离线。
- **参考实现**（仅核对行为与字段）：`life/PeriodScreen.kt`、`BmiScreen.kt`、`WoodfishScreen.kt`、`LifeGridScreen.kt`、`AlmanacScreen.kt`、`KinshipScreen.kt`、`DanmakuScreen.kt`、`ScoreboardScreen.kt`、`SubscriptionScreen.kt`、`StopwatchScreen.kt`、`RecipeScreen.kt`、`LifeExtrasScreen.kt` 使用 Kotlin/Compose 与 SharedPreferences 重新实现核心本地逻辑，未复制上游 APK 内代码或资源；未移植 Room/DataStore/WorkManager 通知/桌面小部件等完整外壳。传统黄历、周公解梦、闲鱼黑话等仅作文化/生活参考。

## 四十、R79 按 GitHub 开源清单直移生活技能（iztro / najia / FoodGuard / opencosmetics）

本轮不搬运外部在线接口，而是从公开 GitHub 开源项目清单（733 条依赖、153 个 GitHub 仓库 + 手写许可资产）中选择生活类项目直接移植。四项均为 MIT License，许可副本同时放在 `licenses/` 与 `app/src/main/assets/licenses/`；未新增 Maven/Gradle 依赖（紫微斗数复用工程已有 QuickJS wrapper，六爻干支复用已有 `cn.6tail:lunar:1.7.9`）。按用户长期约束，本轮未运行 Gradle 编译/测试/打包。

### 1. SylarLong/iztro 2.6.5（MIT）
- 上游：`https://github.com/SylarLong/iztro`（tag `v2.6.5`；MIT，Copyright (c) 2023 All Contributors）。
- 使用方式：将上游 npm 包 `iztro` 2.6.5 的单文件 UMD 构建产物原样放入 `app/src/main/assets/life/iztro-2.6.5.min.js`（481,968 字节，SHA-256 `bbd57604b2d167676295e5f68da0fc41b6a5855980b8377a3f1b072a178fed79`），由 `life/ZiweiEngine.kt` 在独立 QuickJS 线程中执行（先注入 `self = globalThis`，再 eval UMD，调用 `iztro.astro.bySolar(...).horoscope(...)`），Kotlin 层只做 JSON 投影，不改写排盘算法。
- 页面：`life/ZiweiScreen.kt`。十二宫、主星/辅煞/杂曜、长生十二神与今日大限/流年/小限/流月/流日/流时四化均来自上游输出；命理内容仅供传统文化参考。
- 许可：`licenses/iztro-MIT.txt`、`app/src/main/assets/licenses/IZTRO_MIT.txt`（内容一致）。

### 2. bopo/najia 2.0.1（MIT）
- 上游：`https://github.com/bopo/najia`（`pyproject.toml` version `2.0.1`，commit `9cf1191`；MIT，Copyright (c) 2019, najia）。
- 使用方式：`life/NajiaEngine.kt` 对上游 Python 实现（`najia/const.py`、`utils.py`、`najia.py`）做逐函数 Kotlin 移植：64 卦表、纳甲表、寻世诀、认宫诀、六亲五行索引、伏神、变卦、六神（随日干起青龙）与旬空；日期干支/旬空通过工程已有 `cn.6tail:lunar:1.7.9` 获取，失败时用本地旬空表兜底。
- 卦辞资产：由上游 `najia/data/guaci.pkl` 离线转为 `app/src/main/assets/life/najia_guaci.json`（59,237 字节，SHA-256 `71fb0b17c6aaed938e038b0146a058ae1ae259a58860f76c361ca42c70d1f30`，62 条）；上游仅 62 条，`艮为山`、`雷风恒` 缺失，本轮未补写，页面如实提示“上游未收录此卦”。
- 页面：`life/NajiaScreen.kt`。输入沿用上游 1 少阳 / 2 少阴 / 3 老阳动 / 4 老阴动；六爻内容仅供传统文化参考。
- 许可：`licenses/najia-MIT.txt`、`app/src/main/assets/licenses/NAJIA_MIT.txt`（内容一致）。

### 3. qjngbac/FoodGuard 1.0.8+9（MIT）
- 上游：`https://github.com/qjngbac/FoodGuard`（tag `v1.0.8`，`app/pubspec.yaml` version `1.0.8+9`；MIT，Copyright (c) 2026 qjngbac）。
- 数据资产：`app/src/main/assets/life/foodguard.db`（3,874,816 字节，SHA-256 `48408ef31450fb7aac2d2d9044b2d572a862ab6ad56c9333c7d4d3edb918370c`）原样取自上游 `app/assets/knowledge/foodguard.db`。库内 `knowledge_meta` 标注 `knowledge_version=20261001-2`、`data_quality=SEED（种子数据，未经官方原文逐条核对）`、`source_summary` 为“种子整理表（待与 GB 2760-2024 / JECFA / IARC 官方文本核对）”；页面与报告均明确标注为种子数据，仅作筛查参考，不构成食品安全或医疗结论。
- 代码移植：`life/IngredientEngine.kt` 用 Kotlin 重写上游客服离线逻辑（上游 `app/lib/domain/service/` 与 `core/util/text_normalizer.dart`）：配料表清洗与 OCR 常见错字纠偏、括号感知拆分与复合配料展开、`additive`/`additive_alias`/`raw_material` 匹配（精确/别名/盐型归一化/OCR/包含/Levenshtein）、添加剂扣分 AP（位置因子、数量放大、同类叠加、混合甜味剂、只标功能类别名、70 分上限）、NOVA 1–4 分类与扣分（0/2/6/12，长配料表 +3，封顶 15）、10 类过敏原别名检测与假朋友排除、风险分级与硬规则降档兜底；日期无关逻辑与上游逐条核对。**范围边界**：本页输入只有配料表，未移植营养评分（缺营养成分表输入）、食品类别合规判定（`compliance_judge.dart`）、人群建议（`population_advisor.dart`）与个人过敏原订阅（`UserProfile`），得分仅由 `100 - (AP + 加工度扣分)` 计算并将硬规则降档差额单列为“规则兜底”。
- 页面：`life/IngredientScreen.kt`：食品配料分析（支持条码/产品名查 3,012 条种子产品并回填配料表）、风险明细、过敏原提示、逐项识别与知识库版本/SEED 声明。
- 许可：`licenses/FoodGuard-MIT.txt`、`app/src/main/assets/licenses/FOODGUARD_MIT.txt`（内容一致）。

### 4. AndyZhuang/opencosmetics（MIT）
- 上游：`https://github.com/AndyZhuang/opencosmetics`（`package.json` version `1.0.0`，commit `e3d879c`；MIT，Copyright (c) 2026 open-cosmetics contributors）。
- 数据资产：`app/src/main/assets/life/inci_zh_map.json`（587,773 字节，SHA-256 `8f0e8119b662d26994295d011473833385badc27c6f05af16bc35f6df95ee106`，9,362 条中文名→INCI），原样取自上游 `lib/zh_inci_map.json`。
- 使用方式：`life/IngredientEngine.kt` 载入 JSON 建立中文名→INCI 与 INCI→中文名双向映射，`life/IngredientScreen.kt` 的“化妆品 INCI”页签按行/逗号分割查询；未收录条目返回“未收录”，不改写原文。未打包上游化妆品规则/成分画像数据（`data/rules.json`、`data/ingredient_profiles.json` 等），因此本页不做化妆品合规或风险评分。
- 许可：`licenses/opencosmetics-MIT.txt`、`app/src/main/assets/licenses/OPENCOSMETICS_MIT.txt`（内容一致）。

### 5. 范围与验证声明
- 本轮从 GitHub 开源清单候选 5 项中先落地 3 个生活技能页面（对应 iztro / najia / FoodGuard+opencosmetics）；`Petterpx/FloatingX`（悬浮窗底座）与 `Z-Anatomy`（3D 人体解剖）未纳入本轮，未复制其代码或资源。
- 新增 7 个 Kotlin 文件：`life/ZiweiEngine.kt`、`ZiweiScreen.kt`、`NajiaEngine.kt`、`NajiaScreen.kt`、`IngredientEngine.kt`、`IngredientScreen.kt`、`LifeSkillScreen.kt`；接线 `ui/QfRoutes.kt`、`ui/MainScreen.kt`、`MainActivity.kt`、`ui/screens/ToolsScreen.kt`。未改动版本号（仍为 2.6 / versionCode 26）。
- 验证边界：仅做词法/括号静态检查、Node 运行 iztro、Python 对 najia 4096 组爻值做 Kotlin 逻辑镜像与上游比对、FoodGuard 数据库结构与常量核对、资源哈希核对；**未运行 Gradle 编译/单测/打包，未真机验证**，静态检查不能替代编译与真机验收。

## 四十一、R80 剩余生活在线功能（60s API / 12306 官方公开接口）

- 参考实现：仅用于核对工具集合与交互字符串；页面逻辑与界面为本工程 Kotlin/Compose 实现，未复制 APK 内代码或资源。

### 1. 60s API（Vikiboss/60s，MIT）
- 上游：`https://github.com/vikiboss/60s`，公开服务根 `https://60s.viki.moe`，API 文档 `https://docs.60s.viki.moe/`。
- 许可证：MIT，Copyright (c) 2022-Present Viki `<hi@viki.moe>`；原文见 `licenses/60s-API-MIT.txt` 与 `app/src/main/assets/licenses/60S_API_MIT.txt`（两者一致，1,083 字节，SHA-256 `787fca056b13c7f75e71cf490b18f450eda47448b03a73c8b93bb80af047d640`）。
- 使用方式：本工程不打包上游代码，仅由 `life/LifeWeb.kt` 发起公开 GET 请求；涉及端点 `/v2/60s`（每日简报）、`/v2/today-in-history`（历史上的今天）、`/v2/baidu/hot`、`/v2/weibo`、`/v2/zhihu`、`/v2/toutiao`（今日热榜）、`/v2/gold-price`（金价）、`/v2/fuel-price?region=`（各省油价）。
- 数据与缓存：响应短时缓存在本机 SharedPreferences，不上传用户数据；新闻、热榜、历史词条、金价、油价内容的版权归原来源站点/作者所有，页面保留来源说明与原文/来源链接。金价、油价等行情仅供参考，不构成投资或交易建议。

### 2. 中国铁路 12306 站名表与公开余票接口
- 站名表来源：中国铁路 12306 官方 `https://kyfw.12306.cn/otn/resources/js/framework/station_name.js`（抓取时 `station_names` 共 3,423 个去重电报码站名）。
- 离线资产：`app/src/main/assets/life/railway_stations.json`（294,355 字节，SHA-256 `78aa0e5128a6e1c31097f3279428c0bd3d0064545d3b1c43bcd2e4fe4d652cbf`），字段为电报码/站名/拼音/简拼/城市；仅用于离线搜站与站码映射。
- 余票查询：`life/RailwayScreen.kt` 的 `RailwayApi` 按官方页面流程先访问 `otn/leftTicket/init?linktypeid=dc` 建立会话并读取当前查询路径，再以只读 GET 请求余票接口；不下单、不绕过验证码、不保存账号或身份信息。查询结果仅作出行参考，以 12306 官方实时页面为准。
- 权利声明：站名数据与余票接口版权归中国铁路 12306 所有，未声明开源许可证；本工程仅作功能参考数据与只读查询使用。

## 四十二、R127 官方组件库 mochi-compose 0.7.0 与全部已发布子模块

- 上游：`https://github.com/feice11/mochi-compose`（Apache-2.0，Copyright 2026 mochi-compose contributors），本地镜像 `/home/user/refs/mochi-compose` commit `7f70c868`，Maven Central 版本 `0.7.0`。
- 许可原文：`licenses/mochi-compose-Apache-2.0.txt`（Apache License 2.0 全文，11,358 字节）。
- 接入坐标（`app/build.gradle.kts`，均为 `0.7.0`）：`io.github.feice11:mochi-compose`（核心库：主题、分组列表、按钮、开关、滑块、弹窗、面板、提示、形状与效果等 60 份组件文档）、`mochi-ios`（iOS 配色与玻璃材质）、`mochi-nothing`（黑白灰点阵外观）、`mochi-icons`（Lucide 1.86.0 图标集，2,170 个图标）、`mochi-material3`（已有 Material 3 主题桥接）、`mochi-nav-typed`（类型安全路由扩展）、`mochi-navigation3`（Navigation 3 扩展）。
- 图标许可：`mochi-icons` 内置 Lucide 图标采用 ISC License（部分版权归 Cole Bemis 2013-2026 / Feather，其余归 Lucide Contributors 2026），原文见 `licenses/mochi-icons-Lucide-ISC.txt` 与上游 `mochi-icons/src/androidMain/assets/mochi-icons/LICENSE-lucide.txt`。
- 未接入模块：`mochi-markdown`（Markdown 富文本）未发布到 Maven Central（`maven-metadata.xml` 404），本轮不列入依赖；待上游发布后再补。
- 代码使用：不复制上游源码到本工程，只以 Maven 依赖引入；新增界面 `app/src/main/java/com/toolbox/allinone/ui/screens/MochiGalleryScreen.kt`（真实组件图册，入口在设置页「设计组件图册」），宿主仍使用工程现有 Material 3 主题，通过 `MochiMaterialTheme` 映射配色/字阶/圆角；两套外观卡片分别用 `MochiIosTheme`、`MochiNothingTheme` 包裹。
- 传递依赖（由上游 POM/module 元数据引入）：`androidx.graphics:graphics-shapes:1.1.0`、`org.jetbrains.kotlinx:kotlinx-collections-immutable:0.5.2`、`com.materialkolor:material-color-utilities:4.1.1`、`io.github.kyant0:capsule:2.1.3`、`io.github.kyant0:backdrop:1.0.6`（工程原有同版本）、`org.jetbrains.kotlinx:kotlinx-serialization-core/json:1.11.0`、`androidx.navigation3:navigation3-runtime:1.0.1`。
- 验证边界：仅依赖解析 + 静态审计 + Kotlin 编译校验；未真机/模拟器实机运行，未打包 APK。

## 四十三、R128 Markdown 富文本子模块源码引入（mochi-markdown）

- 背景：`mochi-markdown` 未发布到 Maven Central（`maven-metadata.xml` 与 0.7.0 POM 均为 404），R128 按上游源码方式引入以补齐全部子模块。
- 上游与许可：`https://github.com/feice11/mochi-compose`（Apache-2.0，Copyright 2026 mochi-compose contributors），本地镜像 commit `7f70c868`；许可原文见 `licenses/mochi-compose-Apache-2.0.txt`。
- 源码范围：上游 `mochi-markdown/src/commonMain/kotlin/ui/feice/mochi/markdown/` 下 10 个 `.kt` 文件（合计 1,691 行：`MochiMarkdown.kt`、`MochiMarkdownDefaults.kt`、`MochiMarkdownDocument.kt`、`MarkdownBlockReader.kt`、`MarkdownEscapes.kt`、`MarkdownGeometry.kt`、`MarkdownInlineReader.kt`、`MarkdownRowLayout.kt`、`MarkdownTable.kt`、`MarkdownText.kt`）原样复制到 `app/src/main/java/ui/feice/mochi/markdown/`，保留原包名与 Apache-2.0 SPDX 文件头，未改写上游逻辑。
- 解析器依赖：`org.jetbrains:markdown:0.7.18`（JetBrains，Apache-2.0，`https://github.com/JetBrains/markdown`），版本与上游 `gradle/libs.versions.toml` 一致；许可原文见 `licenses/jetbrains-markdown-Apache-2.0.txt`。
- 界面使用：`MochiGalleryScreen.kt` 的 `GalleryMarkdown` 调用 `MochiMarkdown` 演示标题、行内格式、列表、任务清单、引用、代码块、表格与链接；点击链接由图册拦截并弹提示，不拉起浏览器。
- 验证边界：静态审计 + Kotlin 编译校验；未真机/模拟器运行，未打包 APK。

## 四十四、R129 main 分支新增组件源码适配（mochi-compose main 新增文件）

- 上游与许可：`https://github.com/feice11/mochi-compose`（Apache-2.0，Copyright 2026 mochi-compose contributors），本地镜像 commit `7f70c868`；许可原文见 `licenses/mochi-compose-Apache-2.0.txt`。
- 来源范围：上游 main 分支比 Maven `0.7.0` 发布包多的 12 个新增源文件。本轮保留原包名与 Apache-2.0 文件头，复制 10 个到 `app/src/main/java/ui/feice/mochi/`：`basic/MochiLoadingButton.kt`、`basic/MochiStat.kt`、`basic/MochiMessageBubble.kt`、`basic/MochiMessageBubbleDefaults.kt`、`effect/content/ExpandableTextLayout.kt`、`effect/content/MochiExpandableText.kt`、`list/MochiListInputRow.kt`、`list/MochiLoadMore.kt`、`picker/DateRangeText.kt`、`picker/MochiDateRangeField.kt`，提供 7 个新增公开组件（加载按钮、读数/读数行、消息气泡/消息行、可展开文字、加载更多、列表输入行、日期范围）。
- 未纳入：`basic/MochiLabeledIconButton.kt`（依赖上游重构后的内部按钮内核 `ButtonCore`、`ButtonSlideHandle`、`bodyGlassSpec`、`LocalMochiButtonGroup` 等，不从源码引入整个按钮系统无法工作）与 `gesture/SecondaryClick.kt`（含 `expect/actual` 多平台声明，单平台 Android 工程不适用）；两文件未复制进工程。
- 最小兼容改动（详见 `app/src/main/java/com/toolbox/allinone/ui/theme/QfMochiMainCompat.kt`，Apache-2.0 衍生）：官方 0.7.0 把 `opaqueButtonColor`、`ListCardClip`/`LocalListCardClip`、`smoothAlphaMaskGradient`、`mochiPointerInput` 标为 `internal`，在兼容层改名实现 `qfOpaqueButtonColor`、`QfListCardClip`/`QfLocalListCardClip`、`qfSmoothAlphaMaskGradient`、`qfMochiPointerInput`；调用点改写：`MochiLoadingButton` 改用 `qfMochiPointerInput`；`MochiMessageBubbleDefaults` 用公开 `groupedContainer()` 合成不透明底色；`MochiMessageBubble` 用公开 `BasicText` 替代内部 `MochiMeasuredText`；`MochiStat` 用 `TextMeasurer` 测量单数字基线替代内部 `rememberDigitGlyphs`，并移除内部预览开关判断；`MochiExpandableText` 移除预览开关判断；`MochiListInputRow`、`MochiDateRangeField` 用中文文案替代内部字符串资源；`MochiDateRangeField` 用 `Locale.getDefault()` 替代内部 `currentLocale()` 并修正 0.7.0 下 `next.start` 空安全判断。
- 验证边界：静态审计 + Kotlin 编译校验；未真机/模拟器运行，未打包 APK。

## 四十五、R130 组件库全量落地（标签图标按钮适配 / 设置页与首页组件化 / 类型路由层）

- 上游与许可：`https://github.com/feice11/mochi-compose`（Apache-2.0，Copyright 2026 mochi-compose contributors），本地镜像 commit `7f70c868`；许可原文见 `licenses/mochi-compose-Apache-2.0.txt`。
- `basic/MochiLabeledIconButton.kt`（Apache-2.0 衍生，清风工具箱适配）：上游 main 分支实现依赖核心库 internal 的 `ButtonCore`、`bodyGlassSpec`、`IconLabel`；官方 0.7.0 AAR 中这些符号仍为 internal。本工程按上游公开 API 与外观语义做等价实现：圆形图标按钮复用 0.7.0 公开 `MochiIconButton`，下方标签使用 `MochiTheme.textStyles.footnote`，整格点击与无障碍角色保持一致。上游同文件的 `MochiLabeledIconDropdown`（依赖内部菜单内核）未纳入。
- 设置页组件化：`SettingsScreen.kt` 主列表包裹 `MochiMaterialTheme(useMochiControls = true)` 主题桥，分组标题改 `MochiTheme.textStyles.navTitle` / `footnote`，分组卡改 `MochiListCard`，设置行改 `MochiListRow`，开关改 `MochiSwitch`；现有设置项、回调签名与数据读写不变。
- 首页组件与主题适配：`HomeScreen.kt` 接入 `MochiMaterialTheme(useMochiControls = true)`，搜索框改 `MochiTextField`，分类芯片改 `MochiChip`，概览操作栏 `HomeActionDock` 改 `MochiLabeledIconButton`。
- 类型安全路由层：新增 `ui/QfTypedRoutes.kt`（`sealed class QfTypedRoute` 26 个对象 + 3 个参数化数据类、`fromLegacy` 兼容桥、`navigateTyped`、`navigateRootTabTyped`）；迁移根 Tab、天气/时钟/日历/指南针/计算器/备忘录/健康/设备、设置页主要入口、设计预览与图册路由；其余 160+ 业务路由继续经字符串路由兼容桥运行。
- 验证边界：静态审计 + Kotlin 编译校验；未真机/模拟器运行、未跑 screenshotTest、未打包 APK。

## 四十六、R132 第二批页面组件库落地（工具中心 / 工作台 / 收藏 / 记录）

- 上游与许可：`https://github.com/feice11/mochi-compose`（Apache-2.0，Copyright 2026 mochi-compose contributors），本地镜像 commit `7f70c868`；许可原文见 `licenses/mochi-compose-Apache-2.0.txt`。
- 使用方式：不新增依赖、不复制新上游源码，只调用已接入的公开组件。四个高频页面统一包裹 `MochiMaterialTheme(useMochiControls = true)`；`ToolsScreen.kt` 搜索框改 `MochiTextField`、分类筛选改 `MochiChip`、布局卡与工作台卡改 `MochiListCard`；`WorkbenchScreen.kt` 入口与最近使用/收藏/操作分组改 `MochiListSection` + `MochiListRow`；`FavoritesScreen.kt` 与 `RecordsScreen.kt` 的卡片和行改 `MochiListCard` + `MochiListRow`。
- 行为边界：数据加载、持久化键、收藏/删除/打开回调、路由与懒加载 key 保持不变；未改版本号（仍为 2.6 / versionCode 26）。
- 验证边界：仅静态审计与静态核对；未运行 Gradle 编译、未打包 APK、未真机/模拟器运行。

## 四十七、R133 第三批页面组件库落地（全局搜索 / 文件工具 / 数据中心 / 诊断中心 / 生活工具入口）

- 上游与许可：`https://github.com/feice11/mochi-compose`（Apache-2.0，Copyright 2026 mochi-compose contributors），本地镜像 commit `7f70c868`；许可原文见 `licenses/mochi-compose-Apache-2.0.txt`。
- 使用方式：不新增依赖、不复制新上游源码，仅调用已接入的公开组件。全局搜索、文件工具、数据中心、诊断中心与生活工具入口五个页面统一包裹 `MochiMaterialTheme(useMochiControls = true)`。
- 组件替换：全局搜索的搜索框改 `MochiTextField`，分类/最近搜索/常用入口改 `MochiChip`，结果行与起始面板卡改 `MochiListCard` + `MochiListRow`；文件工具的万能打开、设备存储、能力入口与最近文件改 `MochiListCard` + `MochiListRow`；数据中心的周期筛选改 `MochiChip`，周期卡与下一步卡改 `MochiListCard`，概览与数据模块改 `MochiListSection` + `MochiListRow`，快捷入口改 `MochiChip`；诊断中心的系统状态改 `MochiListSection` + `MochiListRow`，最近异常与继续诊断卡改 `MochiListCard`，快捷入口改 `MochiChip`；生活工具入口的分类芯片与工具行改 `MochiChip`、`MochiListCard` + `MochiListRow`（同文件其他生活工作台屏幕本轮未改）。
- 行为边界：数据加载、筛选、刷新、复制诊断报告、删除、导航回调、路由契约与持久化键保持不变；versionCode 26 / versionName 2.6 不变。
- 验证边界：仅静态改码与静态审计；未运行 Gradle 编译、未打包 APK、未真机/模拟器运行。

## 四十八、R134 全仓页面组件库化第一批（高频入口六页）

- 上游与许可：`https://github.com/feice11/mochi-compose`（Apache-2.0，Copyright 2026 mochi-compose contributors），本地镜像 commit `7f70c868`；许可原文见 `licenses/mochi-compose-Apache-2.0.txt`。
- 使用方式：不新增依赖、不复制上游源码、不改主题定义；仅调用已接入公开组件。备忘、待办、日期、二维码、天气、时钟六页接入 `MochiMaterialTheme(useMochiControls = true)`，页面内输入框改 `MochiTextField`，筛选/快捷芯片改 `MochiChip`，待办卡片改 `MochiListCard`。
- 行为与主题边界：不修改主题配色、iOS/液态玻璃主题定义、主题切换与偏好键；不改路由、数据层、业务逻辑与持久化键；页面控件外观随当前主题映射为组件库统一规范。
- 验证边界：仅静态改码与静态审计；未运行 Gradle 编译、未打包 APK、未真机/模拟器运行。

## 四十九、R135 全仓页面组件库化第二批（文件与文档工具五页）

- 上游与许可：`https://github.com/feice11/mochi-compose`（Apache-2.0，Copyright 2026 mochi-compose contributors），本地镜像 commit `7f70c868`；许可原文见 `licenses/mochi-compose-Apache-2.0.txt`。
- 使用方式：不新增依赖、不复制上游源码、不改主题定义；五个文件工具页统一经公开入口外包 `MochiMaterialTheme(useMochiControls = true)` 主题桥，原页面实现迁入私有 `XxxScreenContent`，公开函数签名、路由与业务逻辑不变。
- 组件替换：文件预览、Excel 转 PDF、文档扫描、批处理、文件分析五页的 `NativeSurfaceCard` 全部改 `MochiListCard`；文件预览/Excel 转 PDF/文档扫描的 `FilterChip` 改 `MochiChip`；批处理任务名称输入改 `MochiTextField`（占位符替代浮动标签）。
- 行为与主题边界：不修改主题配色、iOS/液态玻璃主题定义、主题切换与偏好键；不改路由契约、数据层与持久化键；versionCode 26 / versionName 2.6 不变。
- 验证边界：仅静态改码与静态审计；未运行 Gradle 编译、未打包 APK、未真机/模拟器运行。

## 五十、R136 全仓页面组件库化第三批（阅读中心与阅读器）

- 上游与许可：`https://github.com/feice11/mochi-compose`（Apache-2.0，Copyright 2026 mochi-compose contributors），本地镜像 commit `7f70c868`；许可原文见 `licenses/mochi-compose-Apache-2.0.txt`。
- 使用方式：不新增依赖、不复制上游源码、不改主题定义。阅读中心、换源中心与阅读器公开入口外包 `MochiMaterialTheme(useMochiControls = true)` 主题桥，原实现迁入私有 `XxxContent`，公开签名、路由契约与业务逻辑不变。
- 组件替换：阅读中心 9 个 `OutlinedTextField` 改 `MochiTextField`（密码字段走 `secure = true`，多行规则/粘贴区走 `singleLine = false`）、4 个 `FilterChip` 改 `MochiChip`；换源中心 `AssistChip` 改 `MochiChip`；阅读器视觉规则编辑器与批注编辑/导入 3 个输入框改 `MochiTextField`；阅读器导航正文搜索改 `MochiTextField`。
- 行为与主题边界：不修改主题配色、iOS/液态玻璃主题定义、主题切换与偏好键；不改路由、数据层与持久化键；versionCode 26 / versionName 2.6 不变。
- 验证边界：仅静态改码与静态审计；未运行 Gradle 编译、未打包 APK、未真机/模拟器运行。

## 五十一、R137 全仓页面组件库化第四批（音乐五页）

- 上游与许可：`https://github.com/feice11/mochi-compose`（Apache-2.0，Copyright 2026 mochi-compose contributors），本地镜像 commit `7f70c868`；许可原文见 `licenses/mochi-compose-Apache-2.0.txt`。
- 使用方式：不新增依赖、不复制上游源码、不改主题定义。音乐个人页、在线搜索页、最近播放页、音乐主题面板、本地曲库页公开入口统一包 `MochiMaterialTheme(useMochiControls = true)` 主题桥，原实现迁入私有 `XxxContent`。
- 组件替换：个人页 3 个输入框改 `MochiTextField`；在线搜索页搜索框改 `MochiTextField`（保留自定义清除回调）、聚合平台与类型芯片改 `MochiChip`；最近播放页搜索框改 `MochiTextField`、时间与排序芯片改 `MochiChip`；音乐主题面板 HEX 输入改 `MochiTextField`（保留非法值提示文案）、动态色与风格芯片改 `MochiChip`；本地曲库页搜索框改 `MochiTextField`、分组模式芯片改 `MochiChip`。
- 行为与主题边界：不修改全局主题与阅读主题定义/配色/切换/偏好键；音乐原有独立 `music_theme` 偏好写入逻辑不变；不改路由与数据层；versionCode 26 / versionName 2.6 不变。
- 验证边界：仅静态改码与静态审计；未运行 Gradle 编译、未打包 APK、未真机/模拟器运行。

## 五十二、R138 全仓页面组件库化第五批（音乐弹层与导入五页）

- 上游与许可：`https://github.com/feice11/mochi-compose`（Apache-2.0，Copyright 2026 mochi-compose contributors），本地镜像 commit `7f70c868`；许可原文见 `licenses/mochi-compose-Apache-2.0.txt`。
- 使用方式：不新增依赖、不复制上游源码、不改主题定义。音效增强、收听提醒、自定义音源、口味选择、歌单导入五个面板公开入口统一包 `MochiMaterialTheme(useMochiControls = true)` 主题桥，原实现迁入私有 `XxxContent`。
- 组件替换：音效预设/设备/动态模式 3 组芯片改 `MochiChip`；提醒重复与提前通知 2 组芯片改 `MochiChip`；自定义音源模式与日志级别 2 组芯片改 `MochiChip`；口味语言与歌手 2 组芯片改 `MochiChip`；歌单导入平台筛选 2 个芯片改 `MochiChip`、输入框改 `MochiTextField`（多行 `maxLines = 3`）。
- 行为与主题边界：不修改主题定义/配色/切换/偏好键；不改路由、数据层与持久化键；versionCode 26 / versionName 2.6 不变。
- 验证边界：仅静态改码与静态审计；未运行 Gradle 编译、未打包 APK、未真机/模拟器运行。

## 五十三、R139 全仓剩余页面一次性迁移（旧控件直调清零）

- 上游与许可：`https://github.com/feice11/mochi-compose`（Apache-2.0，Copyright 2026 mochi-compose contributors），本地镜像 commit `7f70c868`；许可原文见 `licenses/mochi-compose-Apache-2.0.txt`。
- 使用方式：不新增依赖、不复制上游源码、不改主题定义。对全仓剩余 129 个含旧控件文件批量迁移：`NativeSurfaceCard` → `MochiListCard`（点击卡片改 `Modifier.clickable`）、`FilterChip`/`AssistChip` → `MochiChip`、`OutlinedTextField` → `MochiTextField`（label→placeholder、多行 maxLines、密码 secure、错误提示、前导/尾随内容映射）。
- 保留项：`ui/theme/QfButtons.kt` 的 `QfFilterChip` 与 `ui/theme/ThemeComponents.kt` 的 `NativeSurfaceCard` 作为包装实现保留内部 Material 调用；`CinemaFilterChip` 为业务自定义封装未动。
- 行为与主题边界：不改主题定义/配色/切换/偏好键、路由、数据层与持久化键；versionCode 26 / versionName 2.6 不变。
- 验证边界：`compileDebugKotlin` 通过（JDK 17，4GB 容器临时 `-Xmx2560m`）；4 项静态审计 + 质量门禁 + 安全回归 17/17 通过；未打包 APK、未真机运行。

## 五十四、R140 全局组件库主题桥与 release 打包

- 上游与许可：`https://github.com/feice11/mochi-compose`（Apache-2.0，Copyright 2026 mochi-compose contributors），本地镜像 commit `7f70c868`；许可原文见 `licenses/mochi-compose-Apache-2.0.txt`。
- 使用方式：在 `MainActivity` 的 `ToolboxTheme` 内层、应用内容根部包一层 `MochiMaterialTheme(useMochiControls = true)`，让全仓页面与弹窗统一命中组件库主题映射；只读取当前 `MaterialTheme.colorScheme/typography/shapes`，不修改主题定义、配色、主题切换或偏好键。
- 嵌套兼容：已有页面级 `MochiMaterialTheme(useMochiControls = true)` 仍可保留，嵌套桥读取外层主题并与当前主题一致。
- 打包：release 正式包 `assembleRelease` 通过（JDK 17，跳过 `lintVitalRelease`/`lintVitalAnalyzeRelease`，命令行临时 `-Xmx2450m`），输出通用 release APK。
- 验证边界：`compileDebugKotlin` 与 `assembleRelease` 均通过；4 项静态审计 + 质量门禁 + 安全回归 17/17 通过；未真机运行。

## 五十五、R141 启动闪退修复与统一存储目录

- 本回合未新增或升级任何第三方依赖、上游源码或资产；仅调整应用自身存储路径、日志目录与路由初始化。
- 涉及变更：新增 `core/storage/AppStorage.kt`；修改 `QfTypedRoutes.kt`、`CrashExport.kt`、`QfLog.kt`、`MusicLog.kt`、`MusicDownloader.kt`、`VideoDownload.kt`、`ImageSaveSupport.kt`、`CloudDriveRepository.kt`、`DirectStore.kt`、`LocalUpdate.kt`、`module-chart/ChartExporter.kt` 与 `feature-yunx` 的 `StorageDirs.kt` 等路径常量；不改变任何上游许可与版权声明。
- 行为与版本边界：versionCode 26 / versionName 2.6 不变。
- 验证边界：静态审计与本地 release 构建；未真机运行。

## 五十六、R142 全量启动与设计逻辑审计 + 单 arm64 release

- 本回合未新增或升级任何第三方依赖、上游源码或资产；仅改应用自身路由表、偏好读取封装、外部入口白名单、静态/单测审计脚本与 Gradle ABI splits 配置。
- 涉及变更：新增 `core/storage/SafePrefs.kt`、`tools/audit_r142_startup_safety.py`、`app/src/test/java/com/toolbox/allinone/ui/QfTypedRouteStartupTest.kt`；修改 `QfTypedRoutes.kt`、`MainActivity.kt`、`DiagnosticScreen.kt`、`Theme.kt`、`MainScreen.kt`、`Navigation.kt`、`HomeScreen.kt`、`ToolLayoutStore.kt`、`WaterIntakeStore.kt`、`MusicGlass.kt`、`ReaderReadingStatsStore.kt`、`tools/check_dex_runtime_classes.py`、`tools/audit_mochi_integration.py`、`app/build.gradle.kts`；不改变任何上游许可与版权声明。
- 行为与版本边界：versionCode 26 / versionName 2.6 不变；只输出 arm64-v8a release APK。
- 验证边界：静态审计、JVM 初始化单测、release 编译打包与 APK 签名/dex 字节码校验；未真机/模拟器运行。

## 五十七、v81 清风影厅播放控制层移植 NextPlayer UI

- 上游与许可：`https://github.com/anilbeesetti/nextplayer`（GNU GPL-3.0，Copyright (C) Anil Kumar Beesetti and NextPlayer contributors），参考提交 `472ef50b42858d08f2250287136461067a2cd39c`；许可原文与声明见 `app/src/main/assets/licenses/NEXTPLAYER_GPL-3.0.txt`、`NEXTPLAYER_NOTICE.txt`。清风工具箱整体为 AGPL-3.0，与 GPL-3.0 兼容。
- 移植范围：新增 `media/onlinecinema/NextPlayerCinemaControls.kt`，将 NextPlayer 的 `ControlsTopView`、`ControlsMiddleView`、`ControlsBottomView`、`PlayerSeekbar`（SimpleSlider）、`PlayerButton`、`PlayerLockedControls` 的布局与视觉适配到清风影厅：圆形按钮、顶栏标题/自适应内联动作/更多、中央上一集/64dp 播放暂停/下一集、底部时间药丸/当前集药丸/细轨进度条/横滑动作行、锁屏解锁钮。
- 修改说明：移除 NextPlayer 的 Koin/ViewModel、Media3 compose progress state、章节/音轨/解码器等播放器内部依赖，改接清风影厅现有 ExoPlayer 状态与选集、线路、倍速、睡眠定时、投屏、画中画、画面比例、重载业务；手势快进/快退与亮度/音量 HUD 保留本地样式。
- 行为边界：只替换清风影厅 `OnlineCinemaPlayerScreen.kt` 的控制层 UI，未改播放源、云端源加速、选集/线路/剧集进度/片尾卡/云源播放逻辑；未改 `VideoCenterScreen.kt` 本地视频中心；versionCode 26 / versionName 2.6 不变。
- 验证边界：仅静态改码与静态测试；未运行 Gradle 编译、未打包 APK、未推送、未真机/模拟器运行。
