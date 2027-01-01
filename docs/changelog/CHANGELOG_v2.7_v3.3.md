# 清风工具箱 v2.7–v3.3 历史变更归档（已合并）

> 原根目录 `CHANGELOG_v2.7.md`–`CHANGELOG_v3.3.md` 已合并至本文件，保留原文与原始文件名索引。

## 合并索引

- `CHANGELOG_v2.7.md`
- `CHANGELOG_v2.8.md`
- `CHANGELOG_v2.9.md`
- `CHANGELOG_v3.0.md`
- `CHANGELOG_v3.1.md`
- `CHANGELOG_v3.2.md`
- `CHANGELOG_v3.3.md`

<!-- CHANGELOG_START:CHANGELOG_v2.7.md -->

## CHANGELOG_v2.7

# 清风工具箱 v2.7 更新公告记录

> 记录时间：2026-12-20（UTC+8）  
> 版本基线：versionName 2.7 / versionCode 27（R57）

## 一、液态玻璃主题

- 修复首页液态玻璃卡片（概览 Hero、今日状态、高质量工具、最近使用、快捷入口）内部出现生硬亮块/白块：GLASS 主题取消 `Surface.shadowElevation` 与 `Modifier.shadow`（原先 10dp/18dp/4dp），改为半透明渐变 + 白色描边 + 棱镜高光表达层次。根因定位为 Compose 1.11 半透明 `Surface` + elevation 阴影会把内容区域重复叠绘一层底色；layoutlib 截图可稳定复现。
- Haze 依赖由 `0.4.0` 升级到 `1.6.10`（依赖 androidx.compose.ui 1.8.0，与项目 1.11.4 兼容；1.7.3 依赖 Compose 1.12.0 不采用）。0.4.0 反编译确认没有 RenderEffect/BlurEffect，所谓模糊只是 tint 覆盖层。
- 迁移到新 API：`Theme.kt` 的壁纸与液态玻璃背景、`MainScreen.kt` 的 NavHost 改用 `Modifier.hazeSource(state, zIndex, key)`（NavHost zIndex=1，背景 zIndex=0）；`LiquidCapsuleNav`、`FeatureLiquidGlassCapsuleNav`、`QfHazeGlassSurface` 改用 `clip(shape)` + `Modifier.hazeEffect(state, HazeStyle(...))`。底部胶囊底色不透明度 0.56 → 0.42（可用真实模糊时），特性页导航 0.88/0.78/0.70 → 0.52/0.40/0.34，深色同步降低。
- 说明：Android 12+ 走 RenderEffect 真实模糊，Android 8.1–11 由 Haze 自动回退半透明遮罩；未在真机验证前不宣称真机通过。

## 二、音乐

- 排行榜入口不再只属于网易云：发现页榜单区在无官方榜目录（QQ/酷狗/酷我/咪咕/B站/汽水等）时，保留「查看完整排行榜 · 切换平台 →」按钮，进入 `MusicRankingsScreen` 切换平台查看分类榜；网易云路径保持原官方榜横滑 + 全部榜单。
- 逐字歌词平滑时钟 `LyricPlaybackClock` 改为 Double 锚点；速率校正上限 ±6% → ±3%，每次 500ms tick 只走目标速率的 35%，不再让擦除速度突变；硬同步阈值 450 → 520ms。帧循环使用 `withFrameNanos` 内 `elapsedRealtimeNanos` 采样，进度相同不写状态，减少无效重绘。

## 三、天气地图

- 天气页地图卡整张可点开全屏地图，按钮由「全屏地图」改为「打开地图 ↗」；无全屏回调时仍保留点按省内切换。
- 全屏地图新增「在地图中打开 ↗」：通过 `geo:` Intent 唤起系统地图 App（无地图 App 时回退 OpenStreetMap 网页）。
- 全国天气地图数据源扩展：Open-Meteo 请求增加 `rain/showers/snowfall/surface_pressure/is_day` 与 `hourly=visibility`，按当前小时对齐取能见度（米→km）；`WeatherMapPoint`、缓存 encode/decode、详情面板新增能见度、昼夜、降雨、阵雨、降雪、本站气压、昼长。

## 四、清风影厅引擎适配（参考 4k聚合.py）

- `parseAppleCmsPlayLines` 线路上限 6 → 12；新增 `videoLineQualityRank` 按真 4K/2160/UHD > 1080/蓝光/超清/FHD > 720/高清 > 其他稳定排序；新增 `mergeVideoLines` 按「线路名 + 首尾集 URL + 集数」去重、同名不同源加序号、真 4K 优先，最多 16 条。
- `mergeVideoSearchEntries(entries, keyword)` 同名同年条目跨源合并线路（详情跨源补线），保留来源标签与 sourceCount；新增相关性分层排序：原名/归一化完全一致 4 > 去季数/标点后一致 3 > 前缀 2 > 包含 1；同步更新 VideoCenterScreen 两处与 OnlineCinemaScreen 一处调用。
- 仅适配聚合/排序层；未搬运 Python 源站爬虫与外部 Spider 协议，未做真机播放验证。

## 五、验证

- `:app:compileDebugKotlin` 离线增量构建通过（`/home/user/qf_r57_compile3.log`，BUILD SUCCESSFUL in 5m 35s）。
- 新增单测 7 项：`LyricPlaybackClockTest`（3）、`VideoEngineAdaptationTest`（3）、`WeatherMapServiceTest`（1）；首轮时钟测试期望值写错（未计锚点 500ms），修正后重跑通过（`/home/user/qf_r57_test1.log`、`/home/user/qf_r57_test2.log`）。
- 液态玻璃首页 layoutlib 截图复现与修复后对比见 `GlassThemeScreenshotTestKt` 参考图（本轮已重新渲染，见 `/home/user/qf_r57_shot3.log`）。
- 未真机安装点按：Haze 真模糊观感、地图 App 唤起、逐字歌词实听流畅度、影视线路排序/换源需真机复测。

<!-- CHANGELOG_END:CHANGELOG_v2.7.md -->

<!-- CHANGELOG_START:CHANGELOG_v2.8.md -->

## CHANGELOG_v2.8

# 清风工具箱 v2.8 更新公告记录

> 记录时间：2026-12-20（UTC+8）  
> 版本基线：versionName 2.8 / versionCode 28（R58）

## 一、天气地图内置化

- 移除 R57 的「在地图中打开 ↗」外跳逻辑（`Intent(Uri.parse("geo:..."))` 与 OpenStreetMap 网页回退），全屏天气地图不再离开应用。
- 全屏地图新增「定位当前城市」按钮：选中当前城市所在省份，并用当前城市投影坐标放大 2.4x 居中显示；地图卡入口文案改为「全屏地图」，整卡点击进入内置全屏地图。
- 随包底图仍由 `ChinaMapLoader.load` 读取 assets 资源，离线显示省界与南海诸岛；天气点位仍与首页地图卡共用缓存。

## 二、音乐平台切换更醒目

- 新增共享组件 `media/MusicPlatformSwitch.kt`：`MusicPlatformSwitchButton` 为主题色 14% 浅底胶囊 + 45% 主题色描边 + `SwapHoriz` 切换图标 +「平台」小字 + 平台名称 + `ArrowDropDown` 箭头。
- 替换发现页搜索条 `DiscoverSearchBar` 与搜索结果页 `MusicSearchScreen` 原来的透明底纯文字下拉，点击后仍弹出原平台菜单，逻辑不变。

## 三、清风影厅对齐 Voyage 底层设计（取链 / 信息显示 / 排版）

参考反编译的 Voyage 1.1.4 `CmsSource`、`CmsPlayList`、`PlayResolver` 与 `VodDetailPageKt`：

- **CMS 元数据**：`VideoEntry` 新增 `category/actor/director/score/updatedAt/cmsVodId`；`appleCmsEntry` 按 Voyage 解析 `type_name/vod_actor/vod_director/vod_douban_score|vod_score/vod_time/vod_content|vod_blurb`，并清理 HTML 标签与实体。
- **线路解析**：`parseAppleCmsPlayLines` 按 Voyage `CmsPlayList` 重写——`#`/换行分集、`$` 片段优先取首个 `http(s)://` 或 `//`（`//` 自动补 `https:`）、无 URL 且 ≥2 段时取第二段、单集无名标「正片」、多集无名标「第N集」、重复线路名追加序号、最多 12 条线路 / 每线路 500 集，保留画质降序。
- **详情懒补全**：新增 `fetchAppleCmsDetail(source, vodId)`，以 `ac=videolist&ids=<vod_id>` 请求单条详情，优先匹配 `vod_id`；影厅打开 CMS 详情时在 IO 线程懒补全线路与简介/导演/主演/评分/类型/更新时间，并回写列表与观看快照；失败提示「详情接口未返回更多信息」。
- **收藏持久化**：`CinemaFilm` 增加地区/类型/导演/主演/评分/更新状态/更新时间/`cmsSourceId`/`cmsVodId` 字段，`CinemaFavoriteStore` 同步读写；CMS 线路与直链持久化上限由 6 提升到 12。
- **分阶段取链**：新增 `media/onlinecinema/CinemaStreamResolver.kt`，对应 Voyage `ResolveStage`（解析播放页 → 嗅探网页资源 → 校验播放地址）与 `StreamVia`（直链 / 页面解析 / 网页嗅探）。直链直接进播放器；非直链播放前抓取播放页，按 Voyage 正则提取 `m3u8/mp4/flv/mpd`（同时支持相对路径、转义斜杠、过滤广告域名），页面无结果时尝试 iframe；候选地址用 Range 探针校验后再进入播放器，并携带 UA/Referer。解析失败在页面状态栏提示且不跳转。
- **详情页排版**：元信息卡展示评分（星标）、类型、地区、导演、主演、更新（状态+时间）；线路胶囊标注「直链/需解析」，选集支持正序/倒序切换与展开全部；新增「当前线路」信息条与「复制地址」按钮；补全中显示 loading 行。

## 四、验证

- `:app:compileDebugKotlin` BUILD SUCCESSFUL，8m43s（`/home/user/qf_r58_compile4.log`；首轮编译错误为 `CinemaPlayerSource?` 可空调用，已修正）。
- `:app:testDebugUnitTest` 全量 148 项全部通过（0 失败 0 错误，`/home/user/qf_r58_test6.log`）。新增 `CinemaVoyageAdapterTest` 4 项覆盖 Voyage 线路解析、重复线路名/正片默认、页面候选提取与广告过滤、直链判定。
- `:app:updateDebugScreenshotTest --tests CinemaShowcaseScreenshotTestKt` BUILD SUCCESSFUL，3m41s（`/home/user/qf_r58_shot1.log`）；`CinemaApiDetailShowcaseScreenshot` 重新渲染，确认元信息卡、直链/需解析线路标识、正序切换与复制地址条正常显示（`/home/user/qf_r58_cinema_detail.png`）。
- `:app:assembleRelease -x lintVital*`：首轮 `-Xmx2432m` 在 `optimizeReleaseResources` 因内存耗尽 aapt2 阻塞（`/home/user/qf_r58_release1.log`）；终止后以 `-Xmx1536m --max-workers=1` 增量重跑 BUILD SUCCESSFUL 3m29s（`/home/user/qf_r58_release2.log`）。
- 三架构 APK 经 `aapt2 dump badging` 确认 `versionCode='28' versionName='2.8'`、minSdk 29 / targetSdk 35、native-code 匹配；`apksigner verify --print-certs` 三包签名 SHA-256 均为 `8252166e...a6362d`，与 R57 一致；dex 标记命中 22 处。
- 未真机/模拟器安装点按；真实片源取链与详情接口返回需真机复核。

<!-- CHANGELOG_END:CHANGELOG_v2.8.md -->

<!-- CHANGELOG_START:CHANGELOG_v2.9.md -->

## CHANGELOG_v2.9

# 清风工具箱 v2.9 更新公告记录

> 记录时间：2026-12-20（UTC+8）  
> 版本基线：versionName 2.9 / versionCode 29（R59）  
> 主题：全功能静态审查 + 参考开源项目的四处能力补全

## 一、全功能审查结论

- **工具入口**：`ui/screens/ToolsScreen.kt` 的 `toolItems` 共 66 个条目，`ui/MainScreen.kt` 共 108 处 `composable(...)` 路由注册；对照 `QfRoutes` 与 `Screen` 枚举逐项核对，除 `tool_hub/*` 合并入口及 `tool_music` / `tool_reader` 别名跳转外全部可达。
- **占位排查**：全仓库检索 `TODO / FIXME / 待实现 / 尚未实现 / 暂未实现 / NotImplementedError / 开发中 / 敬请期待 / 即将上线 / 暂未开放`，命中 0 处；页面主体均已实现，无空壳页。
- **上一轮审计残留**：修复 `ROUND287` 指出的四处过小触控目标——音乐发现页「更多」36→44dp、工具管理上移/下移 28→40dp、快捷工具移除与选择 36→44dp。
- **文档同步**：根目录 `README.md` 顶部从过时的 v2.5 / Round286 描述更新为 v2.9 当前状态，并保留历史章节。

## 二、视频处理新增四种操作

参考开源 Android FFmpeg 项目的能力与配方（仅参考思路与 FFmpeg 滤镜，不新增依赖；当前工程使用既有 FFmpegKit）：

- `yangjie10930/EpMedia`（MIT）：支持剪辑、滤镜、倒放音视频等；<https://github.com/yangjie10930/EpMedia>
- `microshow/RxFFmpeg`：支持倒放音视频、添加滤镜等；<https://github.com/microshow/RxFFmpeg>

落地内容：

- `VideoToolkitEngine.Operation` 新增 `BRIGHTEN`（提亮）、`CONTRAST`（对比度）、`DENOISE`（降噪）、`REVERSE`（倒放）。
- 新增 `EffectLevel` 三档：轻度 / 标准 / 强力；`effectFilter(operation, level)` 生成并展示实际滤镜：
  - 提亮：`eq=brightness=...`（0.080 / 0.160 / 0.240）
  - 对比度：`eq=contrast=...`（1.150 / 1.300 / 1.450）
  - 降噪：`hqdn3d=s:s:3s:3s`（0.5 / 1.0 / 1.5 档）
- 倒放：有音轨时使用 `-vf reverse -af areverse`，无音轨仅 `reverse`；界面提示会缓存整段画面、长视频更慢且占内存。
- `VideoToolkitScreen` 增加对应选项面板、滤镜预览文本、图标穷举分支与输出文件名后缀（`brighten_*` / `contrast_*` / `denoise_*` / `reversed`）。

## 三、文字工具新增进制转换

- 新增 `texttools/BaseConverter.kt`：支持 2–36 任意进制互转，使用 `BigInteger` 支持负数与超过 `Long` 范围的大数；匹配输入进制时识别 `0x / 0b / 0o / 0d` 前缀；非法字符与空输入给出中文错误。
- `TextToolsScreen` 模式列表新增「进制」：输入/输出进制芯片（2/8/10/16/32/36）、转换、交换进制按钮。

## 四、网络诊断新增 Wake-on-LAN

- 新增 `network/WakeOnLan.kt`：解析冒号/短横线/点分/纯 12 位十六进制 MAC；构造标准 102 字节魔术包（6×`0xFF` + MAC 重复 16 次）；通过 UDP 9 发送并可指定广播地址。
- `NetworkDiagnosticsScreen` 新增「唤醒」Tab：MAC 输入、广播地址（默认 `255.255.255.255`）、说明文案、发送按钮与结果卡片；MAC 校验失败直接提示。

## 五、二维码新增相册识图

- `QRCodeScreen` 扫描页新增「从相册识别」按钮（相机权限拒绝页也可用），通过 `PickVisualMedia` 选图。
- 使用系统 `ImageDecoder` 软件解码并限制长边 1600px，`RGBLuminanceSource + HybridBinarizer + MultiFormatReader(TRY_HARDER)` 识别；识别成功回填结果并锁住相机重复解析。

## 六、验证

- `:app:compileDebugKotlin`：首轮报 `Float`/`Double` 类型不匹配（`effectFilter`），修正后 BUILD SUCCESSFUL 4m40s（`/home/user/qf_r59_compile2.log`；首轮 `/home/user/qf_r59_compile1.log`）。
- `:app:testDebugUnitTest`：全量 155 项通过（0 失败 0 错误 0 跳过，33 个测试套件，`/home/user/qf_r59_test1.log`）。
- 新增单测：`BaseConverterTest`（3 项）、`WakeOnLanTest`（2 项）、`VideoEffectRecipeTest`（2 项），共 7 项。
- Release 打包与 APK 校验：首轮 `-Xmx1536m` 在 `:app:mergeDexRelease` 因 D8 堆内存不足失败（`/home/user/qf_r59_release1.log`）；单独 `-Xmx2300m` 重跑 `:app:mergeDexRelease` 成功（`/home/user/qf_r59_release2.log`），再以 `-Xmx1536m` 增量 `:app:assembleRelease -x lintVitalAnalyzeRelease -x lintVitalRelease` BUILD SUCCESSFUL 3m29s（`/home/user/qf_r59_release3.log`）。三包 `aapt2` 确认为 2.9/29、签名 SHA-256 `8252166e...a6362d`，dex 标记命中新类与公告 ID。
- **未验证边界**：无真机/模拟器，未实际点按新面板、未在真实局域网唤醒设备、未用真实相册图片识别二维码、未在真机 FFmpeg 执行新滤镜/倒放；上述仅通过编译、JVM 单测与静态核对确认。

<!-- CHANGELOG_END:CHANGELOG_v2.9.md -->

<!-- CHANGELOG_START:CHANGELOG_v3.0.md -->

## CHANGELOG_v3.0

# 清风工具箱 v3.0 更新公告记录

> 记录时间：2026-12-20（UTC+8）  
> 版本基线：versionName 3.0 / versionCode 30（R60）  
> 主题：听歌识曲 + 音乐界面增强 + 全版本权限触发适配 + MT 风格 APK 分析器

## 一、新增「听歌识曲」

- 入口：音乐顶栏「识曲」胶囊、音乐发现页「听歌识曲」流光声波卡片、「我的」页「你的音乐」首项；新路由 `music_recognize`（`QfRoutes.MUSIC_RECOGNIZE`，走音乐主题配色）。
- 采集与指纹：`media/MusicRecognizer.kt` 使用 `AudioRecord` 以 48 kHz 单声道 PCM16 录制 6 秒（设备不支持 48 kHz 时回退 44.1 kHz 并重采样到 288000 样本），通过隐藏 WebView 加载 `assets/music_recognize/recognize.html`，在 `shouldInterceptRequest` 中提供 `afp_bundle.js`、`afp.wasm` 与 `/pcm`；页面调用 `module.exports.Encode(data,0,6,0)` 生成声学指纹并回调 `QfFingerprintBridge`。
- 匹配：`MusicRecognizer.matchFingerprint` 向 `https://interface.music.163.com/api/music/audio/match` 提交 `sessionId / algorithmCode=shazam_v2 / duration=6 / rawdata=<指纹> / times=2 / decrypt=1`；`parseMatchResponse` 读取 `data.result[].song`（id、name、artists、album、duration、score）并按匹配度去重排序，封面 URL 统一升级 HTTPS。只上传声学指纹，不上传原始录音。
- 页面：`media/MusicRecognizeScreen.kt` 含 IDLE / LISTENING / ENCODING / MATCHING / RESULT / ERROR 状态机；黑胶旋转、三圈呼吸声波、聆听进度环、32 条实时波形、弹簧按钮与结果入场动画；结果卡支持封面/匹配度/命中位置展示与直接播放。麦克风权限首次进入自动弹系统框，永久拒绝引导系统设置，返回自动刷新。
- 指纹参考开源项目 `/home/user/qf_r60_ref/NeteaseCloudMusic-Audio-Recognize` 的 `afp.wasm` / 浏览器 bundle（仅作协议与指纹算法参考，最终改为页面内注入 `require/module` 适配层，无额外依赖）。
- 端到端验证（桌面 Chromium，非安卓真机）：用真实歌曲 6.2 秒 48 kHz PCM 生成 1644 字符指纹，POST 匹配接口返回 `Komplexe - 雄之助`（song id 1914659931，score 80，时长 138080 ms）；`from=0` 与 `from=4` 两种偏移均命中。

## 二、音乐 UI 与动画增强

- `MusicTopBar` 新增「识曲」胶囊（44dp 触控高度，跟随 Voyage/原生主题配色与边框），左侧黑胶按钮在播放中切换为跳动的四柱均衡器（暂停时恢复静态音符）。
- 发现页搜索条下新增 `MusicRecognizeBanner`：流光斜扫 + 9 柱声波缓慢起伏 + NEW 徽标 + 圆形麦克风 +「开始识别」胶囊，四套音乐主题共用同一信息结构，仅配色/圆角跟随主题。
- `MusicMineScreen`「你的音乐」分组新增「听歌识曲」入口（Mic 图标 + 说明文案）。

## 三、全版本权限触发适配与权限中心

- 重写 `core/permission/PermissionCenter.kt`：
  - 模块从 3 个扩至 8 个：WEATHER / ALARM / STEPS / CAMERA / MICROPHONE / AUDIO_LIBRARY / ALL_FILES / INSTALL_APPS。
  - 版本策略：`runtimePermissionsFor(module, sdkInt)`（Android 13+ 音频用 `READ_MEDIA_AUDIO`、旧版用 `READ_EXTERNAL_STORAGE`；Android 13+ 闹钟通知用 `POST_NOTIFICATIONS`；Android 10+ 步数用 `ACTIVITY_RECOGNITION`）；`requiresExactAlarm(31+)`、`requiresFullScreenIntent(34+)`、`requiresAllFilesAccess(30+)`、`requiresInstallUnknownApps(26+)`。
  - 请求记录 `markPermissionRequested / wasPermissionRequested`、`shouldShowRationale`、`isPermanentlyDenied`；系统设置跳转 `openAppSettings / openExactAlarmSettings / openFullScreenIntentSettings / openAllFilesSettings / openInstallUnknownAppsSettings`（带 NEW_TASK 与失败回退）。
- 重写 `core/permission/PermissionGate.kt`：首次进入若缺失权限且从未请求过则**直接弹系统权限框**；曾拒绝或只缺特殊权限时展示说明框；永久拒绝弹出「前往系统设置」；从系统设置返回 `ON_RESUME` 自动刷新，特殊设置按准时闹钟 → 全屏提醒串行引导。
- 重写 `ui/screens/PermissionCenterScreen.kt`：列出全部 8 模块与缺失项，进度条 + 就绪数，`ON_RESUME` 刷新，按缺失项显示授权/系统设置/准时闹钟/全屏提醒/所有文件访问/安装未知应用按钮，按钮行横向滚动避免溢出。
- 补齐页面权限触发：
  - `MusicLibraryScreen`：首次进入未授权且未请求过自动弹对应版本音频权限；永久拒绝显示系统设置入口；返回前台刷新并在授权后自动 reload。
  - `QRCodeScreen` / `MagnifierScreen`：首次进入自动弹相机框，永久拒绝不再空弹并引导系统设置，返回刷新。
  - `PhoneLabScreen` 分贝仪：首次进入自动弹麦克风框，永久拒绝引导系统设置，返回刷新。
  - `FileCleanerScreen`：`hasDeepAccess` 改为可观察状态，`ON_RESUME` 重读 `Environment.isExternalStorageManager()`，修复从系统设置返回不刷新。
  - `MediaPlayerScreen` 与 `MusicDiscoverScreen` 下载通知权限：永久拒绝时改跳系统设置，不再无效重复 launch。
- 静态核对：`AndroidManifest.xml` 已声明上述全部权限（含 `POST_NOTIFICATIONS`、`SCHEDULE_EXACT_ALARM`、`USE_FULL_SCREEN_INTENT`、`MANAGE_EXTERNAL_STORAGE`、`REQUEST_INSTALL_PACKAGES`、`ACTIVITY_RECOGNITION`、`CAMERA`、`RECORD_AUDIO`、定位）；`StatusNotifier` 保留 Android 13+ 无通知权限直接 return 与 Android 14+ `canUseFullScreenIntent()` 判断。

## 四、MT 风格 APK 分析器（自研子集，非 MT 源码移植）

- 说明边界：MT 管理器是闭源商业软件，无法移植其源码；本轮新增 `filetools/ApkAnalyzerScreen.kt` 的「APK 分析器」（工具分类「文件」，路由 `file_apk_analyzer`），仅实现自研的 MT 风格常用分析/提取能力，不含 MT 源码，不提供回编译与改包签名；双栏文件管理沿用既有 `FileBrowserScreen`。
- 能力：通过 SAF 选择 APK；`ApkInspector.inspect` 本地解析应用名、包名、版本/版本号、min/target SDK、DEBUG 标记、文件大小与 SHA-256；`PackageManager.getPackageArchiveInfo` 读取签名证书 SHA-256、组件数量（Activity/Service/Receiver/Provider）与权限列表；`ZipFile` 统计 ZIP 总条目、DEX 数、ABI、`resources.arsc`，按类型与体积排序展示前 160 项（AndroidManifest、classes*.dex、lib/*.so、resources.arsc、META-INF 签名、assets、其他）；支持将单个条目提取到用户通过 SAF 选择的位置。
- 纯函数单测：条目分类、ABI 解析、排序等级、字节格式化与 SHA-256。

## 五、版本与验证

- 版本升级：`AppVersion.NAME = "3.0"`、`CODE = 30`，`app/build.gradle.kts` versionCode 30 / versionName 3.0；应用内公告新增 `v3_0_recognize_permission_apk_2026_12_20`；README 顶部更新为 v3.0。
- 编译：`:app:compileDebugKotlin` 首轮报 `MusicTopBar` 均衡器 `getValue`/Float-Double、`PermissionCenterScreen` 缺 `Scaffold` 导入、`ApkAnalyzerScreen` 模板引号错误（`/home/user/qf_r60_compile1.log`），修正后 SECOND PASS BUILD SUCCESSFUL 4m37s（`/home/user/qf_r60_compile2.log`）。
- 单测：`:app:testDebugUnitTest` 全量 166 项通过（0 失败 0 错误 0 跳过，36 个测试套件，`/home/user/qf_r60_test3.log`；前两轮分别为识曲样例 score 字段位置与权限 requirement 依赖本机 SDK_INT 导致的测试失败，已把 `requirement(module, sdkInt)` 改为可注入版本参数）。新增单测 11 项：`MusicRecognizerTest`（4 项）、`PermissionVersionPolicyTest`（4 项）、`ApkInspectorTest`（3 项）。
- Release：先 `:app:mergeDexRelease`（`-Xmx2300m`）BUILD SUCCESSFUL 9m5s（`/home/user/qf_r60_release1.log`）；再 `:app:assembleRelease -x lintVitalAnalyzeRelease -x lintVitalRelease`（`-Xmx1536m -XX:MaxMetaspaceSize=448m -XX:ReservedCodeCacheSize=128m`）BUILD SUCCESSFUL 3m40s（`/home/user/qf_r60_release2.log`）。三包位于 `清风工具箱-v3.0-R60-正式包/`：arm64-v8a 182620164B `/125bb44a...a506e`、universal 244783820B `/8c212e8f...aa10`、x86_64 189829342B `/3b9cf166...e4f73`；`aapt2` 确认为 3.0/30、minSdk 29 / targetSdk 35，`apksigner` 签名 SHA-256 `8252166e...a6362d`，内置 `assets/music_recognize/*`，dex 标记命中新公告 ID 与新增类名。
- **未验证边界**：无 ADB/真机/模拟器，听歌识曲在安卓 WebView 内运行 afp.wasm、麦克风 48 kHz 采集、网易云接口在手机网络下的可用性未真机实测；Android 10–15 各版本权限弹窗、系统设置跳转、全屏提醒/所有文件/安装未知应用入口未真机实测；APK 分析器未用真实第三方 APK 在真机点按验证；以上仅通过编译、JVM 单测、静态核对与桌面 Chromium 指纹链路验证确认。

<!-- CHANGELOG_END:CHANGELOG_v3.0.md -->

<!-- CHANGELOG_START:CHANGELOG_v3.1.md -->

## CHANGELOG_v3.1

# 清风工具箱 v3.1 更新公告记录

> 记录时间：2026-12-21（UTC+8）  
> 版本基线：versionName 3.1 / versionCode 31（R61）  
> 主题：MT 管理器风格双窗口文件浏览器 + 本地存储与文件夹面板 + MT 风格 APK 分析器

## 一、设计依据（解包核对）

- 样本：官方 MT 管理器 v2.26.12 APK（只读研究，不分发）。`
/home/user/mt-manager-work/` 保存 apktool 反编译结果、`aapt2 dump resources` 输出、559 个 layout 的结构导出（`layouts_xml/`、`layouts_meta.json`）、`resources_values.txt`、`streams` 及官方手册样张。
- 官方样张：`mt-design/assets/mt-main-dual-pane.png`、`mt-main-file-types.png`、`mt-sidebar-dark.jpg`、`mt-settings.jpg`、`mt-theme-picker.jpg`；拆解文档 `mt-design/MT管理器设计拆解.md`。
- 像素/资源核对结论：
  - 顶栏与状态栏 `#303030`；内容纸面 `#FAFAFA`；主文字约 `#1F1F1F`；次级文字 `#757575`；强调色资源值 `#1E88E5`。
  - 左右窗口之间为 `#9D9D9D` 起、向右渐隐到 `#EAEAEA` 的细分隔带。
  - 文件夹图标方块 `#252525`、白色文件夹；普通文件按类型使用整块彩色方块（官方样张文本蓝约 `#3F5FB0`、压缩包棕 `#7B5448`）。
  - 主界面 = 暗色路径顶栏（菜单 + 路径 + 文件夹/文件/储存摘要 + 溢出）+ 左右双栏列表 + 底部 5 个等距无文字图标（后退/前进/新建/交换/上一级）。
- 边界：仅借鉴布局、色彩与交互模式，不复制 MT 的源码、专有图标、Logo 或品牌素材；APK 分析器为自研能力，不提供回编译、DEX 反编译或改包签名。

## 二、MT 风格双窗口文件浏览器

- 新增 `filetools/MtFileBrowserUi.kt`：与真实页面共用的 MT 风格组件与纯函数：
  - `MtBrowserTopBar`：暗色顶栏，左侧菜单按钮打开本地存储面板，中间 20sp 白色路径 + 12.5sp 灰摘要（`文件夹: N 文件: M 储存: x.xxG/y.yyG`），右侧溢出菜单。
  - `MtBrowserSearchBar`：暗色搜索顶栏，替代原先在 Scaffold 外、容易被遮挡的搜索条。
  - `MtBrowserDivider`：5dp 水平渐变分隔带（`#9D9D9D → #EAEAEA`）。
  - `MtBrowserFileList`：平铺列表/网格；文件夹 `#252525` 底托 + 白色文件夹；文件按扩展名整块着色（文本 `#3F5FB0`、压缩包 `#7B5448`、APK `#2E7D32`、图片 `#7B3FA0`、视频 `#C62828`、音频 `#00838F`、代码 `#00695C`、字体 `#6A1B9A`、其他 `#616161`）；16sp 文件名 + 12sp `yy-MM-dd HH:mm 大小`；选中行浅蓝底 + 蓝色对勾。
  - `MtBrowserBottomBar`：常态 5 个等距无文字图标（后退 / 前进 / 新建菜单 / 交换左右窗口 / 上一级），支持底栏上滑打开本地存储；选中文件后切换为 5 个操作（复制到另一窗口 / 移动到另一窗口 / 删除 / 分享 / 更多：重命名、压缩为 ZIP、属性、取消选择）。
- 重写 `FileBrowserScreen` 主界面：
  - 双窗口默认开启，左右各占 50% 权重，中间渐变分隔；当前窗口顶部 2dp 蓝色焦点线，顶栏路径随当前窗口变化。
  - `PaneState` 新增 `forward` 前进历史；`goUp` 后退时把当前目录压入前进栈，`goForward` 前进并回压后退栈；进入子目录、书签、本地文件夹时清空前进栈；交换窗口同步交换前进/后退栈。
  - 排序弹窗（名称 A-Z/Z-A、大小升/降、按类型）、筛选弹窗（全部/图片/视频/音频/文档/压缩包/安装包/代码/字体 + 显示隐藏项），均作用于当前窗口；搜索仅作用于当前窗口。
  - 权限引导卡片与空目录页改为 MT 扁平纸面 + 深色方块图标 + `MtButton`，移除旧版圆角卡片与胶囊芯片栏。
  - 移除已不再使用的旧单栏 `FilePane` / `FileOperationBar` / `OperationItem` / `QuickNavChip` 死代码。
- 预览：新增 `MtFileBrowserScreenshotTest.kt` 与 `MtFileBrowserShowcase`，真实 Compose 组件渲染 `file-browser-mt-dual.png`（390×780dp）。

## 三、MT 风格「本地存储与文件夹」面板

- 新增 `filetools/MtLocalStorageSheet.kt`：
  - 暗色标题区（主题蓝小字「本地」、白色「本地存储」、灰字容量摘要、关闭按钮）+ 3dp 容量进度条（白 14% 轨道 + 主题蓝填充）。
  - 「本地」分组：根目录 `/`、内部存储、Download、Documents、DCIM、Pictures、Music、Movies；每行 42dp 深色方块 + 彩色角标 + 名称 + 路径 +「打开」标签；点击后打开到当前焦点窗口。
  - 「已添加的文件夹」分组：空态说明或已添加文件夹列表（支持删除）；底部「添加当前目录」（描边）与「添加文件夹」（实心）按钮。
  - 权限说明：Android 11+ 浏览内部存储与根目录需要「所有文件访问」；未授权时可通过 SAF 添加单个文件夹。
- `FileBrowserDialogs`/`FileBrowserScreen` 接线：
  - 新增 `OpenDocumentTree` 添加文件夹 launcher：取持久读写权限、校验目录可读、重名/50 项上限校验；系统未保留长期授权时给出提示。
  - 新增 `openLocalFolder(path)`：存在且可读时直接切到当前窗口并清空历史；不可读且 Android 11+ 未授权时提示并尝试跳到「所有文件访问」设置页。
  - 顶栏菜单按钮与溢出菜单入口改为「本地存储与文件夹」；容量通过 `StatFs` 读取真实总容量/可用容量。
- `FileBrowserVisuals.kt` 新增纯函数：`LocalFolderShortcut`、`LocalFolderKind`、`localStorageFolderShortcuts`、`storageUsedFraction`、`storageSummaryText`。
- 预览：`MtLocalStorageSheetScreenshot` 渲染 `local-storage-mt.png`。

## 四、MT 风格 APK 分析器

- `filetools/MtStyleUi.kt`：MT 风格令牌与组件（`MtPalette`、`MtColors`、`mtPalette`、`rememberMtPalette`、`MtTopBar`、`MtIconTile`、`MtSectionLabel`、`MtDivider`、`MtInfoRow`、`MtPreferenceRow`、`MtBarAction`、`MtBottomBar`、`MtButton`）；浅色纸面/列表/底栏统一 `#FAFAFA`，图标底托 `#252525`。
- 重写 `ApkAnalyzerScreen.kt` UI（保留 `ApkInspector` 等纯解析逻辑）：
  - 无状态 `ApkAnalyzerContent` + 有状态 `ApkAnalyzerScreen`；暗色顶栏显示文件名与摘要，右上「选择 APK」「重新解析」，底栏 5 个等距图标（返回 / 选择 / 复制包名 / 复制签名 / 重新解析）。
  - 内容按扁平分组：安装包信息（54dp 图标底托 + 应用名 + DEBUG 标 + 包名/版本/SDK/大小/条目/DEX/ABI/资源表）、组件计数（四列）、签名证书 SHA-256、声明权限、ZIP 结构（按类型图标底托/角标/颜色 + 条目名 + 类型/大小/压缩后 + 单条提取）。
  - 空态、加载、错误、复制包名/签名提示完整接线。
- 预览：`MtApkAnalyzerLoadedScreenshot`、`MtApkAnalyzerEmptyScreenshot`。

## 五、测试与验证

- `:app:compileDebugKotlin`：修复 `saveBookmarks` 前向引用（移至 launcher 之前）后通过；日志 `/home/user/qf_r61_compile3.log`、`/home/user/qf_r61_compile4.log`、`/home/user/qf_r61_compile5.log`。
- 新增 JVM 单测：
  - `filetools/MtStyleAssetsTest.kt`（4 项）：本地目录快捷入口、容量计算/格式化、MT 调色板 token、APK 条目类型角标/颜色。
  - `filetools/MtFileBrowserUiTest.kt`（4 项）：容量短格式、文件类型色块、未知时间、空目录标题/摘要。
- 全量单测：`:app:testDebugUnitTest` BUILD SUCCESSFUL 5m28s（`/home/user/qf_r61_test1.log`），**174/174 通过**（38 套件，0 失败 0 错误 0 跳过）；新增套件 `MtFileBrowserUiTest` 4/4、`MtStyleAssetsTest` 4/4。
- 截图测试：`:app:updateDebugScreenshotTest --tests ...MtFileBrowserScreenshotTest* --tests ...MtApkAnalyzerScreenshotTest*` BUILD SUCCESSFUL 3m12s（`/home/user/qf_r61_shot5.log`），生成/刷新 4 张参考图（`app/src/screenshotTestDebug/reference/com/toolbox/allinone/ui/preview/`）：`MtFileBrowserDualPaneScreenshot_MT风格双窗口文件浏览器_*.png`、`MtApkAnalyzerLoadedScreenshot_APK分析器 MT风格_*.png`、`MtApkAnalyzerEmptyScreenshot_APK分析器 空态_*.png`、`MtLocalStorageSheetScreenshot_本地存储文件夹 MT风格_*.png`。
- Release 打包：先 `:app:mergeDexRelease`（`-Xmx2300m`）BUILD SUCCESSFUL 7m50s（`/home/user/qf_r61_release1.log`）；再 `:app:assembleRelease -x lintVitalAnalyzeRelease -x lintVitalRelease`（`-Xmx1536m -XX:MaxMetaspaceSize=448m -XX:ReservedCodeCacheSize=128m`）BUILD SUCCESSFUL 3m37s（`/home/user/qf_r61_release2.log`）。三包 `aapt2` 校验 versionCode 31 / versionName 3.1 / minSdk 29 / targetSdk 35 与 ABI 对应；`apksigner` 签名 SHA-256 均为 `8252166e...a6362d`；dex 命中新公告 ID 与 `MtFileBrowserUiKt`/`MtLocalStorageSheetKt`。三包及 SHA-256 见 `清风工具箱-v3.1-R61-正式包/`。

## 六、未验证边界与风险

- 无 ADB / 真机 / 模拟器：双窗口点按、长按多选、SAF 添加文件夹、所有文件访问跳转、上滑面板、搜索输入等在真机上的手势与输入法行为未实测；截图仅是 layoutlib 渲染，不能替代真机验收。
- `Mount`/外置 SD 卡与厂商 ROM 的根目录可读性差异未实测；根目录 `/` 在部分系统上可能列不出内容，可改用内部存储或 SAF 添加文件夹。
- MT 管理器为闭源商业软件，本版本只借鉴布局/视觉语言，不含其源码、专有图标与品牌素材；APK 分析器仍不支持回编译、DEX 反编译与改包签名。

<!-- CHANGELOG_END:CHANGELOG_v3.1.md -->

<!-- CHANGELOG_START:CHANGELOG_v3.2.md -->

## CHANGELOG_v3.2

# 清风工具箱 v3.2 更新公告记录

> 记录时间：2026-12-21（UTC+8）  
> 版本基线：versionName 3.2 / versionCode 32（R62）  
> 主题：Bug 检查与动效增强 + 首页功能栏重设计 + 一键主题套装 + 音乐迷你播放器动效 + 阅读器 7 日统计与自动翻页

## 一、Bug 检查与动效原则落地

- 读取并应用四份技能：`doubao-ui-design`（信息层级与视觉工艺）、`find-animation-opportunities`（动效四道门与克制筛选）、`jetpack-compose-performance`（`references/animation.md`：动画读数延迟到 Draw/Layout，无限动画必须受开关保护）、`apple-design`（按压反馈、可中断、减少动态效果降级）。
- 修复/改进清单：
  1. `media/MusicTopBar.kt`：`MusicTopBarEqualizer` 旧实现直接调用 `rememberInfiniteTransition`，无视「应用动效」开关；现关闭动效时固定静止相位，不再创建无限动画，并读取 `LocalMotionScale` 调整周期。
  2. `media/MusicHomeScreen.kt`：主屏迷你播放器 `AnimatedVisibility` 入场/退场动画此前无条件执行；现遵循 `LocalMotionEnabled`，关闭时使用 `EnterTransition.None/ExitTransition.None`。
  3. `media/MediaMiniPlayer.kt`：Material3 `LinearProgressIndicator` 补 `gapSize = (-1).dp` 与 `drawStopIndicator = {}`，去掉进度末端默认停靠圆点；进度改用缓动追赶播放位置。
  4. `ui/theme/ThemePacks.kt` / `ThemeStudioScreen.kt`：浅色套装卡最初使用白字压浅底，预览自检发现后改为按背景亮度选择深/浅文字。
  5. `ui/theme/ThemeProfileStore.kt` / `ThemeProfileCodec.kt`：应用自定义方案或导入 `.qftheme` 后清除内置套装标记，避免主题工作室高亮错误。
  6. `ReaderHubScreen.kt`：阅读进度条同样去掉 Material3 默认停靠圆点，并增加 7 日柱图入场单次动画。

## 二、首页功能区（设置栏）重设计

- `ui/HomeScreen.kt`：
  - 新增 `HomeActionDock` + `HomeDockAction`：天气（带温度/城市）、公告、设置三项合并为同一行带图标与文字的胶囊动作栏，统一 42dp 点击高度与 `qfClickable` 按压缩放。
  - 非 iOS 概览卡：移除右上角天气小胶囊与两个 48dp 无文字图标，动作栏放到日期下方；颜色继承各主题 `heroChipBackground / heroContent / heroChipContent`，液态玻璃补半透明亮描边，原生渐变卡使用白色 18% 半透明胶囊，暖纸使用陶土色强调。
  - iOS 概览：动作栏放在大标题与日期下方，白底 `surface` + 0.5dp 发丝描边，天气文字用系统蓝，公告/设置为系统前景色；统计白卡紧随其后。
- 三张入口回调与路由保持不变，未改动首页搜索、最近使用、快捷入口、分类 chips 与工具卡逻辑。

## 三、主题功能增强：8 套一键主题套装

- 新增 `ui/theme/ThemePacks.kt`：
  - `ThemePack` 数据类（id/name/subtitle/style/colorSource/accent/mode/navStyle/shape/glassStrength/motionScale/fontFamily/fontScale/amoled/highContrast/backgroundAlpha + 三个预览色）与 `ThemePacks.all` 8 套人工校对组合：
    `aurora_glass` 极夜玻璃、`mist_glass` 晨雾玻璃、`paper_day` 暖纸书卷、`paper_night` 夜读暖纸、`ios_sky` 晴空圆角、`clear_amoled` 纯黑清朗、`google_forest` 松林清朗、`native_ink` 墨黑原生。
  - `ThemePacks.apply(context, pack)` 只写 `ThemeKeys` 白名单键并记录 `theme_pack_id`；`ThemePacks.current(context)` 读取当前套装。
- `ui/screens/ThemeStudioScreen.kt`：
  - 主题风格区之后新增「一键主题套装」横滑卡片（176dp 宽，深/浅色卡自动选文字色，三色预览条 + 当前套装标记），点卡片立即应用整套配置并刷新桌面小组件。
  - 手动点「应用」清除套装标记，允许继续微调；原有配色板、自定义 HEX、显示模式、字体、导航、壁纸、玻璃强度、动效速度、我的主题方案与 `.qftheme` 导入导出全部保留。

## 四、音乐 UI 与动效增强

- 新增 `media/MusicMiniMotion.kt`：`MiniEqualizerBars` 4 柱律动条，相位只在 Canvas Draw 阶段读取；播放且开启动效时循环，暂停或关闭动效时画静态低条，不创建无限动画；周期随 `LocalMotionScale` 缩放。
- `media/MusicTopBar.kt`：标题/副标题改用 `AnimatedContent(targetState = tab)`，开启动效时淡入 + 上滑，关闭时零时长淡入淡出。
- `media/MediaMiniPlayer.kt`：
  - 标题行左侧加入 `MiniEqualizerBars`，标题使用 `AnimatedContent` 淡入淡出；播放/暂停图标加入缩放 + 淡入淡出过渡。
  - 进度条改为 `animateFloatAsState` 缓动追赶（开启动效 LinearEasing 约 480ms，关闭时 snap），2.5dp 高度并去掉停靠圆点。
- `media/MusicVoyageComponents.kt`：Voyage 迷你条以律动条替换静态播放圆点；标题与播放/暂停图标加过渡；进度 Canvas 使用平滑值并在进度末端画圆点（0.01–0.995 区间）。
- 播放页核心逻辑、逐字歌词直线时钟与四套音乐主题信息排版未改动。

## 五、阅读器统计与自动翻页

- `reader/ReaderReadingStatsStore.kt`：
  - 新增按日历史（SharedPreferences `reader_stats_history`，格式 `yyyy-MM-dd=seconds|...`，保留最近 120 天），旧版仅 `reader_stats_day/seconds` 数据会自动并入历史。
  - 新增纯函数 `encodeHistory/decodeHistory`、`dailySeries(history, today, days)`、`streakDays(history, today)`、`totalSeconds(history)`；连续天数在今天未读时从昨天起算。
- `reader/ReaderHubScreen.kt`：
  - `ReadingPulseStrip` 新增「7 日阅读」柱状图（柱高按目标或周最大值比例、今日高亮、单次入场生长动画）、连续阅读天数与累计阅读分钟；保留今日分钟、目标胶囊循环与藏书/进行中/已读完三列。
  - 阅读中心「设置」页新增「快捷排版方案」四档（紧凑/标准/舒适/宽松，复用 `ReaderLayoutPreset`）与「自动翻页（每页停留）」关闭/5/10/15/30 秒。
- `reader/ReaderModels.kt`：`ReaderPreferences` 新增 `autoTurnSeconds` 与 `normalizedAutoTurnSeconds`（仅接受 0/5/10/15/30）。
- `reader/ReaderDefaultPreferencesStore.kt`、`data/reader/ReaderPreferencesRepository.kt`：读写 `auto_turn_seconds` / `autoTurnSeconds`，读入时非法值回退 0，兼容旧数据。
- `reader/ReaderScreen.kt`：
  - 新增自动翻页 `LaunchedEffect`：每秒倒计时，到点调用既有 `turnReaderPage(true)`，复用点击/滑动/仿真卷页/覆盖/平移/滚动全部翻页逻辑；打开菜单/设置、划选文字、后台暂停、重排中自动暂停并清零；换页或换章后重新计时。
  - 阅读界面右下角新增倒计时胶囊（圆形进度 + 剩余秒数），点按可重置计时；设置面板「翻页与交互」新增自动翻页档位按钮与说明。

## 六、GitHub 高星参考与 clean-room 边界

- 通过 `gh-proxy.org` 查询 GitHub API（直连 api.github.com 仍为 403 限流）：
  - `gedoor/legado` 约 47,438★，仓库未声明许可证 → 仅参考阅读统计卡信息顺序与自动翻页设置思路。
  - `readest/readest` 约 27,546★，AGPL-3.0 → 仅参考周视图统计与主题预设卡思路。
  - `RetroMusicPlayer/RetroMusicPlayer` 约 5,449★，GPL-3.0 → 仅参考迷你播放器律动条/标题与图标过渡/平滑进度交互。
- 本轮所有实现均由项目原有 Compose 组件与纯 Kotlin 代码 clean-room 编写，未复制、翻译或改写上游源码、布局、图标、样式表或资源；已在 `THIRD_PARTY_NOTICES.md` 第二十六节登记仓库、星标、许可与借鉴边界。

## 七、测试与验证（详见报告）

- JVM 单测：新增 `ui/theme/ThemePacksTest.kt`（3 项）、`reader/ReaderReadingStatsTest.kt`（7 项）；全量 `:app:testDebugUnitTest` BUILD SUCCESSFUL，**184/184 通过**（0 失败 0 错误 0 跳过）。
- 截图测试：新增 `R62ShowcaseScreenshotTest.kt` 4 张（液态玻璃首页功能区、iOS 首页功能区、一键主题套装、Voyage 迷你播放器），`:app:updateDebugScreenshotTest` 首跑通过并目视检查；首跑发现浅色套装卡白字不可读，修复 `ThemePackCard`（按背景亮度选深/浅文字）后，Debug 全量编译在 4GB 云主机多次 OOM（`-Xmx1800m` OOM，`2600m/3000m` 长时间 GC 抖动，容器禁止 `swapon`），**修复后的主题套装预览图未重渲染**，该张旧图不作为修复后证据交付；其余 3 张预览正常。
- Release：`:app:compileReleaseKotlin`（使用 R61 保留的 Release 增量缓存，2300m 堆）BUILD SUCCESSFUL 5m29s；`:app:mergeDexRelease` 5m14s；`:app:assembleRelease -x lintVitalAnalyzeRelease -x lintVitalRelease` 3m39s；三 ABI 包通过 aapt2/apksigner/dex/sha256 校验；详见 `reports/ROUND291_R62_BUGFIX_MOTION_THEME_READER_20261221.md`。

## 八、未验证边界

- 无 ADB / 真机 / 模拟器：首页动作栏按压手感、主题套装切换、迷你播放器律动、自动翻页节奏与倒计时胶囊、7 日柱图在真机上的实际观感均未实测；layoutlib 截图只能验证静态布局，不能替代真机验收。
- 修复后的主题套装卡预览图未重渲染（Debug 全量编译 4GB 内存不足），需在真机或内存 ≥8GB 构建机补拍确认晨雾玻璃/暖纸书卷文字清晰；Release 编译已包含该修复并通过。
- 自动翻页在超长章节重排、仿真卷页进行中或极低内存设备上的边界表现未做真机压力测试；当前策略是在重排/卷页占用时跳过本轮并将计时归零，下次换页重新计时。
- 7 日统计依赖设备本地日期（`LocalDate.now()`），跨时区/手动改系统日期会产生按字符串日期的历史分段；不做云同步。

<!-- CHANGELOG_END:CHANGELOG_v3.2.md -->

<!-- CHANGELOG_START:CHANGELOG_v3.3.md -->

## CHANGELOG_v3.3

# 清风工具箱 v3.3 更新公告记录

> 记录时间：2026-12-21（UTC+8）  
> 版本基线：versionName 3.3 / versionCode 33（R63）  
> 主题：12 套一键主题套装 + 阅读中心 30 天热力图 + 首页快捷入口顺序调整

## 一、主题：一键主题套装扩充到 12 套

- `ui/theme/ThemePacks.kt` 在原有 8 套基础上新增 4 套，全部沿用 `ThemeProfileCodec` 白名单字段，无新持久化键：
  1. `sakura_glass` 樱雾玻璃：液态玻璃 · 浅色 · 樱粉（`glass` / `pink` / 浅色 / 玻璃胶囊 / 圆角）。
  2. `ocean_ios` 海盐圆角：圆角卡片 · 浅色 · 海盐青（`ios` / `teal` / 浅色 / 玻璃胶囊 / sans）。
  3. `amber_google` 琥珀晴日：清朗 · 浅色 · 琥珀黄（`google` / `amber` / 浅色 / 胶囊导航 / sans）。
  4. `violet_native` 紫夜原生：原生 · 深色 · 星紫（`native` / `purple` / 深色 / 玻璃胶囊 / 标准圆角）。
- 主题套装卡沿用 R62 的亮度判断：预览底色亮度 > 0.5 用深色文字/色条，深色卡用白字，4 套新卡中樱雾玻璃、海盐圆角、琥珀晴日为深字，紫夜原生为白字。
- `ThemePacksTest` 更新为 12 套唯一性与白名单校验，并断言 4 个新 id 存在。

## 二、阅读中心：30 天阅读热力图

- `reader/ReaderHubScreen.kt` 的 `ReadingPulseStrip` 新增「30 天热力图」文字按钮与「本地按日统计 · 最多保留 120 天」提示。
- 新增 `ReadingHeatmapDialog`：
  - 读取 `ReaderReadingStatsStore.dailySeries(history, today, 30)`，按周一至周日对齐（前置空白格补齐），今天格子加主色描边并标「今」，空格使用 surfaceVariant。
  - 颜色按当天秒数 / max(目标秒数, 区间单日最大, 60) 分 4 档透明度（28% / 48% / 70% / 100%），附「少 → 多」图例与「有阅读 N 天」。
  - 底部汇总近 30 天累计分钟、有记录日均分钟、单日最高分钟；标题显示今天日期与连续阅读天数。
- 数据全部来自本地已有 `reader_stats_history`，不新增存储、不联网；旧版仅今日数据继续兼容。

## 三、首页：快捷入口顺序调整

- `ui/screens/ToolLayoutStore.kt` 新增 `moveQuick(context, route, delta)`：在 `quickRoutes` 当前顺序内把入口前移/后移 delta 位并夹到首尾；未保存过时基于默认 8 项排列；顺序变化写入同一 `quick_tool_routes` 键。
- `ui/screens/QuickToolPickerScreen.kt`：
  - 顶部已选卡新增「调整顺序 / 完成排序」按钮（仅已选 ≥2 时可点），提示文案随模式切换。
  - 排序模式用纵向编号列表替换四列网格：每行显示序号、分类色图标、名称与 44dp 上移/下移按钮（首项禁用上移、末项禁用下移），无图标时通过既有无障碍描述说明操作；首页格子实时跟随，SharedPreferences 监听触发刷新。
  - 普通模式保持原四列网格、右上角 × 移除与全部工具搜索/添加行为；恢复默认与 8 项上限不变。
  - 排序模式复用 `NativeSurfaceCard` 与主题色，不新增图片或外部依赖。

## 四、版本与公告

- `AppVersion` 3.3 / 33；新增公告 `v3_3_theme_reader_heatmap_quick_sort_2026_12_21` 位于公告列表首位，保留 R62 及更早历史公告。
- `app/build.gradle.kts` versionCode 33 / versionName "3.3"。
- `README.md` 顶部标题与「当前版本」段更新为 v3.3，v3.2 顺延为「上一个版本」。

## 五、验证

- `:app:compileReleaseKotlin`（Release 增量缓存，`-Xmx2300m`）BUILD SUCCESSFUL 5m17s（日志 `/home/user/qf_r63_compile1.log`）。
- `:app:mergeDexRelease` 与 `:app:assembleRelease` 结果、三包 aapt2/apksigner/sha256/dex 校验见 `reports/ROUND292_R63_THEME_READER_HEATMAP_QUICK_SORT_20261221.md`。
- 本轮不运行 Debug 全量编译与 Debug 截图（4GB 机 Debug 缓存已于 R62 失效，全量编译 OOM）；未生成 R63 截图。

## 六、未验证边界

- 无 ADB / 真机 / 模拟器：30 天热力图在窄屏/大字体下弹窗高度、4 套新主题实际配色、快捷排序列表的点击手感均未真机实测。
- 新增纯 Kotlin 逻辑（`moveQuick` 与热力图网格计算）没有新增独立 JVM 单测；仅通过 Release 编译与静态核对验证。
- 主题套装 R62 修复后的预览图仍未重渲染；本轮延续该已知边界。
- 热力图按自然日字符串与本地日期分组，跨时区或手动改系统日期会产生分段，不做云同步。

<!-- CHANGELOG_END:CHANGELOG_v3.3.md -->

