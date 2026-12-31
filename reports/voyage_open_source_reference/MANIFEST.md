# Voyage APK 开源项目清单（直接提取参考）

- 来源 APK：`voyage-release-1.0.17-alpha.01-arm64-v8a.apk`
- SHA-256：`b613a36e7a061969015f3e74e97379d2ae9bbda7a9ad5ad7b37cfed6944e5593`
- 提取路径：`assets/licenses/*.txt`、`META-INF/jsoup/LICENSE`、`META-INF/thirdparty-LICENSE`、`META-INF/FastDoubleParser-LICENSE`
- 原始许可文件副本：`reports/voyage_open_source_reference/licenses/`
- 说明：以下“清风现状”按当前 `src` 工程源码核对；`未移植` 仅表示当前未引入该能力，不代表许可不允许。

## 一、APK 内 `assets/licenses/` 原始条目（10 项）

| 清单文件 | 上游项目 / 来源 | 许可证 | APK 内实际内容 | 清风现状 | 结论 |
|---|---|---|---|---|---|
| bazi.txt | chxb/chenggu、Ficere/tianji、hkargc/paipan；《三命通会》《穷通宝鉴》 | MIT（chenggu/tianji）、WTFPL v2（paipan）、Public Domain（古籍） | 四柱古籍数据、称骨骨重表与男女歌诀、省市县经纬度；仅数据表，无上游代码 | **已落地**：古籍/调候/日时断语/城市表；Round v38c 接入称骨计算与卡片（lunar-java 换算农历） | 已完成 |
| garbage-sort.txt | Lee-Jp/RefuseClassification、rangyue624/GarbageClassificationSystem、WinriseF/WEB-garbage-sort、chriswangweb/KGData、BoYanZh/QQ-Group-Repeater | Apache-2.0 + MIT | 编译后的垃圾分类词典（TSV，按 GB/T 19095-2019 校订），无上游代码 | **已落地**：离线 5,593 条词库与垃圾分类页 | 已完成 |
| online-music.txt | baiji6/molanyinyueyuan、Replica0110/Lyrico 与 Lyrico-Plugins、nlohmann/json、Signalsmith Stretch/Linear、libebur128、shazamio-core、NeteaseCloudMusicApiEnhanced/api-enhanced | MIT + Apache-2.0 + BSD（queue.h 等） | 在线音乐原生核心：墨澜协议、QRC/KRC/YRC/eapi 歌词、JSON、**变速变调**、**EBU R128 响度**、**Shazam 风格音频指纹**、**网易云 afp.wasm 听歌识曲** | **部分落地**：墨澜脚本与 Lyrico 歌词解析/匹配已接入；**变速变调、响度测量、听歌识曲均未移植** | 下一批重点候选 |
| id-photo.txt | OpenCV Zoo YuNet、Zeyi-Lin/HivisionIDPhotos、ZHKKKe/MODNet、OpenCV | MIT + Apache-2.0 | YuNet 人脸检测 ONNX（随 APK）、Hivision 构图规则；MODNet 抠图权重运行时下载，OpenCV 推理 | **部分落地**：已移植构图/排版规则；当前人脸检测用 Android FaceDetector，未接 YuNet/MODNet/OpenCV | 可按体积与效果决定是否升级 |
| white-noise.txt | Freesound（CC0）、Moodist v3.1.1（MIT）、Pixabay（Content License） | CC0 1.0 + MIT + Pixabay Content License | 环境音运行时联网下载不打包；Moodist 作者自制双耳节拍音频随项目 MIT | **部分落地**：离线 5 段双耳节拍 + 实时白/粉/棕噪音合成；未接入 600+ 联网环境音库 | 可补环境音目录/流式播放 |
| cube-run.txt | Eve-146T/cube-run（commit 338f960…，v2.7）；Fredoka 字体 | GPL-3.0（游戏源码）+ SIL OFL 1.1（字体） | 完整的方块快跑小游戏（Kotlin/Compose 规则与资源） | 未移植 | 游戏，可选非核心；GPL-3.0 需注意组合分发 |
| dino.txt | Chromium 断网小恐龙（components/neterror/resources） | Chromium BSD 风格许可证 | 游戏规则、精灵图 sprite.png 与音效（press/hit/score.ogg） | 未移植 | 轻量小游戏，可选非核心 |
| fastboot.txt | AOSP platform-tools 35.0.2（fastboot）、e2fsprogs mke2fs 1.46.6、f2fs-tools make_f2fs | Apache-2.0 + GPL-2.0 + 各类内置库许可 | 三个静态链接可执行文件（libfastboot.so/libmke2fs.so/libmake_f2fs.so），仅 root 下运行 | 未移植 | 依赖 root，含 GPL-2.0 原生二进制，暂不选 |
| flipside.txt | Nitrome Ltd. 的 Flipside（2008）游戏；Box2DFlashAS3 | 游戏美术/关卡/音乐归 Nitrome Ltd.；zlib（Box2DFlashAS3） | 原版关卡、图形、音乐、音效与 AS3 翻译逻辑 | 未移植 | 专有游戏资产，授权不清晰，不选 |
| tank-trouble.txt | Mads Purup 的 Tank Trouble 2 | 游戏图像/角色/音效归作者，未给开放许可 | 原版游戏逻辑与素材 | 未移植 | 专有游戏资产，授权不清晰，不选 |

## 二、`online-music.txt` 内嵌子组件明细（最值得关注）

| 子组件 | 上游 | 许可证 | 用途 | 清风现状 |
|---|---|---|---|---|
| 墨澜聚合音源 2.3.4（music.js） | https://github.com/baiji6/molanyinyueyuan | MIT | 在线音乐源协议 | 已落地：内置 `assets/lx_sources/molan_2.3.0.js` 经 QuickJS 运行 |
| Lyrico / Lyrico-Plugins 0.3.x | https://github.com/Replica0110/Lyrico 、https://github.com/Replica0110/Lyrico-Plugins | Apache-2.0 | QQ QRC（3DES+zlib）、酷狗 KRC、网易云 YRC/eapi、汽水音乐；候选评分 MusicMatchUtils | 已落地/替代：歌词解码、候选匹配与在线取词已接入 |
| nlohmann/json 3.12.0 | https://github.com/nlohmann/json | MIT | C++ JSON | 未引入（项目使用 Gson/org.json/Kotlin） |
| Signalsmith Stretch 1.4.0 + Linear 0.6.4 | https://github.com/Signalsmith-Audio/signalsmith-stretch 、https://github.com/Signalsmith-Audio/linear | MIT | 高质量变速与变调（保持音高/时长） | **未移植** |
| libebur128 1.2.6 | https://github.com/jiixyj/libebur128 | MIT（+ BSD queue.h） | EBU R128 / LUFS 响度测量 | **未移植**（当前无 LUFS/响度检测） |
| shazamio-core 2.0.0 | https://github.com/shazamio/shazamio-core | MIT | 音频指纹生成与签名格式（algorithm.rs / signature_format.rs） | **未移植**（当前无听歌识曲） |
| NetEase afp.wasm + api-enhanced | https://github.com/NeteaseCloudMusicApiEnhanced/api-enhanced | MIT（胶水/接口）+ 网易云 wasm 归属网易 | 网易云听歌识曲 WebAssembly 识别服务 | **未移植**（无听歌识曲入口） |

## 三、`id-photo.txt` 内嵌子组件

| 子组件 | 上游 | 许可证 | 用途 | 清风现状 |
|---|---|---|---|---|
| YuNet 2023mar ONNX | https://github.com/opencv/opencv_zoo | MIT | 人脸检测框/关键点（随 APK 打包） | 未移植；现用 Android `FaceDetector` |
| OpenCV 运行时 | https://opencv.org | Apache-2.0 | ONNX 推理 | 未移植；现无 OpenCV 依赖 |
| HivisionIDPhotos 构图规则 | https://github.com/Zeyi-Lin/HivisionIDPhotos | Apache-2.0 | 证件照头高/眼线/留白比例与 6 寸排版 | 已移植（Round251） |
| MODNet / hivision_modnet.onnx | https://github.com/ZHKKKe/MODNet | Apache-2.0 | 人像抠图换背景，权重运行时下载 | 未移植 |

## 四、`white-noise.txt` 内嵌子组件

| 子组件 | 来源 | 许可证 | 内容 | 清风现状 |
|---|---|---|---|---|
| 双耳节拍 WAV | Moodist v3.1.1 | MIT | δ/θ/α/β/γ 五段（随 APK 打包） | 已落地为离线音景 |
| 环境音场录音 | Freesound 上传者 | CC0 1.0 | 运行时下载 preview 播放，不打包 | 未移植 |
| 环境音 | Pixabay / Moodist | Pixabay Content License / MIT | 600+ 种自然/环境音分类 | 未移植 |

## 五、`bazi.txt` / `garbage-sort.txt` 子项目

- bazi：chxb/chenggu（MIT，骨重表与女命歌诀）→ **本轮已接入称骨**；Ficere/tianji（MIT，男命歌诀）→ 已接入；hkargc/paipan（WTFPL v2，城市经纬度）→ 已接入；《三命通会》《穷通宝鉴》古籍（Public Domain）→ 已接入。
- garbage-sort：Lee-Jp/RefuseClassification（Apache-2.0）、rangyue624/GarbageClassificationSystem（MIT）、WinriseF/WEB-garbage-sort（MIT）、chriswangweb/KGData（MIT）、BoYanZh/QQ-Group-Repeater（MIT）→ 均以编译后的分类词典落地。

## 六、`META-INF` 基础库条目

| 条目 | 上游 | 许可证 | 说明 | 清风现状 |
|---|---|---|---|---|
| jsoup | https://jsoup.org | MIT | HTML/XHTML 解析 | 已引入 `org.jsoup:jsoup:1.18.3` |
| FastDoubleParser | https://github.com/wrandelshofer/FastDoubleParser | Apache-2.0 | 快速 double 解析 | 未引入（无用例） |
| fast_float | https://github.com/fastfloat/fast_float | MIT | C++ 快速浮点解析 | 不适用（无原生 C++ 解析层） |
| bigint（tbuktu） | https://github.com/tbuktu/bigint | BSD-2-Clause | C++ 大整数辅助 | 不适用 |

## 七、按此清单得到的最直接结论

1. 之前只把 `online-music.txt` 看成“歌词/音源脚本”，遗漏了其中真正独立的功能组件：**听歌识曲（shazamio-core 指纹 + 网易云 afp.wasm）**、**变速变调（Signalsmith Stretch/Linear）**、**响度测量与标准化（libebur128）**。这三项在清风工具箱当前源码中均无对应实现。
2. 若继续按清单补功能，优先级建议：
   - P1：听歌识曲（先移植 shazamio-core 的指纹算法与签名格式；识别接口是否走网易云 wasm 需单独评估网络/授权与包体）。
   - P2：EBU R128 响度检测/标准化（libebur128 体积小，适合音频工具箱/播放器）。
   - P2：变速变调（Signalsmith Stretch/Linear，需要 NDK 原生库与播放器/导出链路改造）。
   - P3：YuNet 人脸检测（需引入 ONNX/OpenCV 运行时，包体增加明显）；Moodist 600+ 环境音（依赖联网下载与缓存策略）。
3. 游戏类（cube-run、dino、flipside、tank-trouble）与 root 工具（fastboot）不建议作为下一批功能组件。


## 八、全量开源依赖清单修正（2026-12-18）

应用内「关于 → 开源许可」由 AboutLibraries 生成，完整数据在 APK 的 `res/M7.json`（资源名被混淆，447 KB）：

- **共 589 个依赖条目**（`uniqueId` 去重后仍为 589），**36 个许可文本键**。
- 分布概况：Apache-2.0 467 条、MIT 27 条、Android SDK License 18 条、BSD-3-Clause 9 条、MPL-2.0 2 条、BSD-2-Clause 2 条、GPL-2.0 1 条、GPL-3.0 1 条、LGPL 若干、其他服务/第三方条款若干；8 条未标注许可证。
- 最大分组：`ai.koog` 44、`io.ktor` 41、`org.jetbrains.kotlinx` 22、`androidx.media3` 17、`androidx.lifecycle` 16、`com.google.android.gms` 16、`io.opentelemetry.kotlin` 13、`com.google.mlkit` 12、`io.coil-kt.coil3` 10。
- 另有两个手写开源条目：`assets/open_source/airplay2-rs.txt`（Pabldi08/airplay2-rs，GPL-2.0）与 `navigation-transitions.txt`（InstallerX-Revived GPL-3.0 + compose-miuix-ui/miuix Apache-2.0）。
- 附件：`aboutlibraries.json`（原始数据）、`dependencies.csv`（589 行表格）、`DEPENDENCIES.md`（可读全量清单）、`open_source/`（两个手写许可）。

> 上文第一节至第七节只覆盖 APK 的 `assets/licenses/` 手工许可清单与 META-INF 基础库，**不是**应用内“开源许可”页的 589 项完整依赖；完整清单以本节的 `DEPENDENCIES.md` / `dependencies.csv` 为准。
