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

## Voyage 四柱古籍与城市表（MIT + WTFPL + Public Domain，Round247）

| 本地文件 | 上游 | 许可 | 移植范围 | 状态 |
|---|---|---|---|---|
| `app/src/main/assets/bazi/classics.json` | Voyage APK `assets/bazi/classics.json`；公开古籍《三命通会》《穷通宝鉴》，骨重/女命诗参 `chxb/chenggu`，男命诗参 `Ficere/tianji` | Public Domain + MIT | 纳音 60 条、调候 10 日干 × 12 月、日时断语 120 组、神煞/关系/十干文本；只取数据表，不含上游源码 | 已接入 `BaziCalculator` 与 `BaziScreen`；未编译 |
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

## Voyage 垃圾分类词库（Apache-2.0 + MIT，Round245）

| 本地文件 | 上游 | 许可 | 移植范围 | 状态 |
|---|---|---|---|---|
| `app/src/main/assets/garbage/dictionary.tsv` | Voyage APK `assets/garbage/dictionary.tsv`；整理自 `Lee-Jp/RefuseClassification`、`rangyue624/GarbageClassificationSystem`、`WinriseF/WEB-garbage-sort`、`chriswangweb/KGData`、`BoYanZh/QQ-Group-Repeater` | Apache-2.0 + MIT | 5,593 条名称/分类码/说明；分类码 1 可回收物、2 有害垃圾、3 厨余垃圾、4 其他垃圾；删除上游注释行，按 GB/T 19095-2019 保留校订结果 | 已接入离线工具页 `GarbageSortScreen.kt`；未编译、未真机验收 |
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

## 墨澜聚合音源 2.3.0（Round251；原脚本随 APK 分发）

- 项目：`https://github.com/baiji6/molanyinyueyuan`，MIT License，作者白姬9527。
- 集成方式：`app/src/main/assets/lx_sources/molan_2.3.0.js` 原样随 APK 分发；用户在“音源工作台”点击“内置 · 墨澜聚合音源 2.3.0”后，`MusicSourceStore.installBundledMolan()` 将其解析为普通 `LxJsSource` 并设为主音源。没有改写脚本，也没有把其后端地址硬编码进 Kotlin。
- 运行边界：脚本仍由现有 QuickJS 运行时执行，受脚本 2 MiB 限制、网络权限与 LX API 子集限制；上游 90+ 后端、Cookie 高音质解锁和平台可用性不由清风保证。
- 许可文件：`licenses/MolanMusic/MIT.txt`、`licenses/MolanMusic/NOTICE.txt`；随 APK 的说明在 `app/src/main/assets/licenses/MOLAN_NOTICE.txt`。
