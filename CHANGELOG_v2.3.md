# Round279（2026-12-13，未编译 APK）：API 调试器请求集合与环境变量

## 请求集合
- 新增 `ApiSavedRequest`、`ApiRequestCollectionStore`；SharedPreferences + Gson，上限 100 条。
- Postman/OpenAPI 多请求全部入集合，cURL/HAR 各 1 条；带 item.name/summary/operationId 或方法+路径名称。
- 顶部“请求集合”弹窗：载入、删除单条、清空（二次确认）；重启后仍在；载入不自动发送。

## 环境变量
- 新增 `ApiVariable`、`ApiEnvironment`、`ApiEnvironmentStore`、`ApiEnvResolver`；单环境，默认 `baseUrl`。
- URL、请求头值、请求体支持 `{{key}}` 单层替换；禁用变量不参与；未定义变量保留并阻止发送/复制。
- 变量弹窗增删改保存；空名/重名拒绝；变量值明文存本机。

## 验证
- `tools/audit_api_env_collection.py` 65/65；`ApiEnvResolverTest` 6/6；`ApiImportExportTest` 9/9；`:app:compileDebugKotlin` BUILD SUCCESSFUL。
- 未真机验收、未打包 APK；单环境、不批量执行、OpenAPI 仅 JSON。

# Round278（2026-12-13，未编译 APK）：API 调试器 cURL/Postman/OpenAPI/HAR 导入与导出

## API 调试器增强
- 新增 `ApiImportExport`：cURL、Postman Collection v2、OpenAPI/Swagger JSON、HAR 解析；cURL/HAR 导出。
- cURL 支持 `-X/-H/-d/-u/-A/-b/--url` 与反斜杠换行；不支持的 `--proxy/--cert` 提示忽略。
- Postman 递归 item、跳过 disabled header、读取 raw/urlencoded/formdata body 与 bearer/basic auth。
- OpenAPI 仅支持 JSON，读取 servers/host、path/query/header 参数、requestBody 示例；HAR 取第一条 request。
- 界面新增导入弹窗、格式芯片、复制 cURL/HAR；导入只填表单，仍需手动发送。

## 验证
- `tools/audit_api_import.py` 43/43；`ApiImportExportTest` 当时 7/7（Round279 扩展到 9/9）；`:app:compileDebugKotlin` BUILD SUCCESSFUL。
- 未真机验收、未打包 APK；OpenAPI 不支持 YAML，Postman 不执行脚本，HAR 不导入 response。

# Round277（2026-12-13，未编译 APK）：视频离线任务排序、批量清理与缓存占用

## 视频离线队列维护层
- 队列新增“最新/最大/状态”三种展示排序；只影响列表顺序，不改 Store 持久化顺序。
- 新增“清理完成/失败 N”与确认框：一次删除全部 DONE/FAILED 记录；HLS/DASH 同时清理应用私有缓存，单文件保留 `Movies/清风影厅` 文件。
- `VideoDownloadRefresh` 增加 `offlineCacheBytes`，从 Media3 `SimpleCache.cacheSpace` 读取；队列有清单任务时显示缓存占用，取消/移除/清理后同步刷新。
- 缓存目录不存在时返回 0，不初始化 `SimpleCache`/数据库。

## 验证
- 新增 `tools/audit_video_offline_sort_clean.py`，29/29 通过；Round276 38/38、Round275 25/25 未回归；`:app:compileDebugKotlin` BUILD SUCCESSFUL。
- 未真机验收、未打包 APK；排序不持久化，缓存占用只含 HLS/DASH 私有缓存。

# Round276（2026-12-13，未编译 APK）：视频离线任务详情、速度/剩余时间与清单暂停恢复

## 视频离线队列深化
- `VideoDownloadTask` 新增 `bytesPerSecond` / `etaSeconds`；刷新时用两次采样的字节差计算速度与 ETA，首次刷新和非运行态为 0，不显示假速度。
- 队列行与任务详情弹窗显示类型、状态、进度、速度、剩余时间、创建时间、保存位置、地址、错误；地址最多 4 行并支持复制。
- 详情动作按状态提供播放、取消、移除；关闭弹窗不改任务。
- Media3 1.5.1 只有队列级暂停/继续，新增“暂停全部清单/继续全部清单”，单文件下载不受影响；不伪造单任务暂停。

## 验证
- 新增 `tools/audit_video_offline_controls.py`，38/38 通过；Round275 的 `audit_video_offline.py` 25/25 未回归；`:app:compileDebugKotlin` BUILD SUCCESSFUL。
- 未真机验收、未打包 APK；速度为 2 秒采样估算，暂停/继续为队列级。

# Round275（2026-12-13，未编译 APK）：视频 HLS/DASH 离线缓存与缓存播放

## 视频单模块深化
- 新增 Media3 `DownloadService` 离线缓存链路：`VideoOfflineDownloadService` + `VideoOfflineDownloads`，用 `DownloadHelper` 解析 HLS/DASH 清单，`SimpleCache` + `DownloadManager` 下载分片。
- 视频播放页“下载到本机”按扩展名分流：MP4/MKV 等单文件仍走系统 DownloadManager 并保存到 `Movies/清风影厅`；`.m3u8/.mpd` 走应用私有缓存，不再提示“暂不支持”。
- 离线任务写入现有队列，新增 `kind`/`offlineId`；本地页每 2 秒自动刷新进行中任务，完成后直接用 `DownloadHelper.createMediaSource` 从缓存播放。
- 取消/移除离线任务会清理 Media3 下载记录与缓存；请求头按 origin 注入分片请求，不写入任务 JSON。

## 验证
- 新增 `tools/audit_video_offline.py`，25/25 通过；`:app:compileDebugKotlin` BUILD SUCCESSFUL。
- 未真机验收、未打包 APK；不支持 DRM、直播 HLS；不把缓存导出到相册。

# Round272（2026-12-13，未编译 APK）：主题可访问性、系统分享与磁贴、PDF 批注与数字签名

## 主题可访问性
- `ThemeKeys` 新增 `FONT_SCALE`（0.85–1.35）与 `HIGH_CONTRAST`；主题工作室增加字体缩放滑杆与高对比度开关，导入/导出同步。
- 字体缩放通过 `LocalDensity.fontScale` 生效，只放大字体，不放大 dp/触控尺寸；高对比度提升正文、次要文字与描边对比。

## 系统分享与磁贴
- MainActivity 支持 `ACTION_SEND`（文本/图片/PDF）、`ACTION_SEND_MULTIPLE`（图片）与 `ACTION_PROCESS_TEXT`；文件进文件工具，文本落备忘录。
- 新增“工具搜索”“新建备忘”两个快捷设置磁贴，Android 14 使用 `PendingIntent` 版本的 `startActivityAndCollapse`。

## PDF 单模块深化
- 新增第 18 种“添加批注”：按页码与相对坐标写入可点击文本便签，输出新 PDF。
- 新增第 19 种“数字签名”：运行时 RSA 2048 自签名证书、可见签名域、PKCS#7 CMS、增量保存；原文件不覆盖。
- 未做 OCR、视频 HLS/DASH 离线、CA 信任链；PDF 签名为本人自签名，不等同于 CA 受信签名。

## 验证
- 新增 `tools/audit_round272_234.py` 56/56；`audit_full_app_features.py` 42/42；组件/主题/弹窗/iOS 控件审计通过；`:app:compileDebugKotlin` BUILD SUCCESSFUL。未真机验收。

# 2.8.0 / versionCode 43（Round172 TOTP 验证器 + 阅读换源/更新提醒，2026-12-06，未编译 APK）

## TOTP 验证器
- 新增 `security/Totp.kt`、`TotpStore.kt`、`TotpScreen.kt`：SHA1/SHA256/SHA512、6/8 位、30/60 秒、Base32、`otpauth://` 解析、二维码图片导入。
- 密钥经 Android Keystore AES-256/GCM 加密后保存；支持动态验证码、倒计时、复制和删除。
- 新增路由 `tool_totp`，工具中心分类「安全」。

## 阅读换源与更新提醒
- 新增 `reader/ReaderSourceTools.kt`、`ReaderSourceCenterScreen.kt`、`ReaderUpdateWorker.kt`：目录更新检查、更新徽标、本地通知、每 12 小时后台检查。
- 换源在启用书源中搜索同名书，按当前章节标题对齐进度，使用 `ReaderLibraryRepository.replace()` 原子替换书架行。
- 新增路由 `reader_source_center`；阅读中心书架增加「换源」入口，工具中心增加「阅读换源与更新」。

## 版本与验证
- `versionCode 42 → 43`，`versionName 2.7.4 → 2.8.0`；`AppVersion.kt` 同步为 `2.8.0/43`。
- TOTP 引擎通过 RFC 6238 向量（`94287082`、`07081804`）；TOTP/阅读换源页面完成本地 Kotlin/Compose 编译检查；未运行 Gradle、未出 APK、未真机验收。

# 2.7.4 / versionCode 42（Round171 API 调试器，2026-12-06，未编译 APK）

## API 调试器
- 新增 `ApiDebugger.kt` / `ApiDebuggerScreen.kt`：GET/POST/PUT/PATCH/DELETE/HEAD、请求头编辑、原始请求体、5–30 秒超时。
- 响应显示状态码、协议、耗时、Content-Type、Content-Length、响应头与正文；正文 512 KB 截断；支持 JSON 格式化和复制。
- 最近 30 条历史只保存方法、URL、状态、耗时，不保存请求体、响应正文、请求头或 Cookie。
- 新增路由 `tool_api_debug`，工具中心新增「API 调试器」。

## 版本与验证
- `versionCode 41 → 42`，`versionName 2.7.3 → 2.7.4`；`AppVersion.kt` 同步为 `2.7.4/42`。
- 引擎与页面完成本地 Kotlin/Compose 编译检查；引擎完成本机 HTTP 200 与 JSON pretty smoke；未运行 Gradle、未出 APK、未真机验收。

# 2.7.3 / versionCode 41（Round170 设备信息移植 + 网络诊断，2026-12-06，未编译 APK）
# 2.7.3 / versionCode 41（Round170 设备信息移植 + 网络诊断，2026-12-06，未编译 APK）

## 设备信息
- `DeviceScreen.kt` 按 Voyage `DeviceProbe` / `DeviceSpec` 补全：设备代号、产品、平台、SOC 厂商/型号/名称、CPU 集群、GPU/OpenGL/Vulkan、ROM、内核、屏幕尺寸、HDR、广色域、摄像头参数、存储/内存标称、运营商、电池容量估算与功率估算。
- 设备采集从主线程移到 `Dispatchers.IO`；30 秒刷新和手动刷新不再阻塞 UI。
- 不读取 IMEI、序列号、Android ID；不新增危险权限。

## 网络诊断
- 新增 `NetworkDiagnostics.kt` / `NetworkDiagnosticsScreen.kt`：Ping（系统 ping + TCP 回退）、DNS 解析、任意 TCP 端口连通性。
- 新增路由 `tool_network_diag`，工具中心增加「网络诊断」入口。
- 支持停止诊断、延迟分级、结果卡片和完成通知。

## 版本与验证
- `versionCode 40 → 41`，`versionName 2.7.2 → 2.7.3`；`AppVersion.kt` 同步为 `2.7.3/41`，修掉关于页版本不一致。
- 设备页/网络页完成本地 Compose 编译检查；网络引擎完成 DNS/TCP JVM smoke；未运行 Gradle、未出 APK、未真机验收。

# 2.7.2 / versionCode 40（Round169 图片工具箱，2026-12-06，未编译 APK）
# 2.7.2 / versionCode 40（Round169 图片工具箱，2026-12-06，未编译 APK）

## 图片工具箱
- 新增 `ImageToolbox.kt` / `ImageToolboxScreen.kt`：比例裁剪、左右/上下微调、旋转/镜像、百分比缩放、JPEG/PNG/WebP 压缩、1–4 张拼图、EXIF 方向修正。
- 新增 `QfRoutes.IMAGE_TOOLBOX = "tool_image"`；工具中心、文件工具页、快捷操作条、导航均已接入。
- 单图 12MP / 8192px、拼图每张 4MP / 2400px 的安全采样上限；全部通过 SAF 输入输出，不联网。
- 未实现自由拖拽裁剪框、RAW、GIF 逐帧、图层、抠图/换背景；证件照只裁尺寸，不换背景。
- 未运行 Gradle、未出 APK；已完成独立 Kotlin 编译、Compose 编译检查和尺寸预估 smoke，真机与 Bitmap 内存待验收。

# 2.7.2 / versionCode 40（Round168 PDF 工具箱，2026-12-06，未编译）

## PDF 工具箱
- 新增 `PdfToolbox.kt` / `PdfToolboxScreen.kt`：多 PDF 合并、按页码提取/删除、指定页旋转、标准密码加密。
- 页码支持 `1-3,5,8-`，重复去重、越界拒绝；全部通过 SAF 选择输入和输出。
- 工具中心、文件工具页、快捷操作条、导航路由均已接入。
- 未实现 PDF 压缩、签名、批注、PDF/A；已加密输入只提示先解除密码。
- 未运行 Gradle、未出 APK；PDFBox 合并且空打开密码加密已做 JVM smoke，真实 SAF/Compose 待真机验收。

# 2.7.2 / versionCode 40（Round166 Lyrico QRC/KRC 歌词移植，2026-12-06，未编译）

## 歌词格式
- 新增 `LyricCodec.kt`：QRC 十六进制密文按 QQ Music 非标准 Triple DES/ECB 解密，再 zlib/raw deflate 解压，从 XML `LyricContent` 属性取正文；KRC 支持 Base64/原始字节，跳过 4 字节魔数、16 字节 XOR、zlib 解压、BOM/首字节处理。
- `LyricParser.parseAny` 自动分流 LRC / YRC / QRC / KRC：QRC 是“文字在前、时间戳在后”的逐字格式，KRC 是“时间戳在前、文字在后”且词偏移相对行首，二者不再误走 YRC 解析。
- 在线歌词 `parseMerged`、翻译/罗马音二级轨、内嵌歌词统一走 `parseAny`，接口直接返回 QRC/KRC 字符串也能解码。

## 在线取歌词
- `LxMusicResolver.lyricDetailed`：QQ 走 `musicu.fcg` 的 `music.musichallSong.PlayLyricInfo/GetPlayLyricInfo` 取 QRC，并带 `trans/roma`；`crypt=1` 的 EncV2 自动退回旧 LRC 接口。
- 酷狗 `fmt=krc` 取 KRC；失败再取 `fmt=lrc`，并修正酷狗返回的 Base64 LRC 未解码问题。
- `MusicApiClient.lyricDetailedAny` 优先使用平台结构化歌词；LX 伪 ID 不再先等 AMLL 6 秒 404；LX 网易云条目用真实数字 `sourceSongId` 取网易云歌词。

## 本地歌词
- 播放页读取歌词改为按字节读取 + `LyricCodec.decodeBytes`，同名歌词从只找 `.lrc` 扩展为 `.lrc` / `.qrc` / `.krc`，手动绑定文件同样支持三种格式。
- 绑定入口与空歌词提示同步改为三格式；`.lrc` 下载逻辑保持不变。

## 验证
- 真实 QQ QRC（songmid `004aJoYT3ia7al`，蔡健雅《Letting Go》）解码出 6409 字 XML，`parseAny` 得到 58 行、首行 0ms 且 15 个逐字片段。
- 真实酷狗 KRC（hash `B3A52A7A958BF0AED0EBFBA2E9A818B7`，周杰伦《晴天》）解码出 8405 字，`parseAny` 得到 63 行、首行 0ms 且 14 个逐字片段。
- 用独立 Kotlin 编译器 + Android 36 `android.jar` 编译 `LyricCodec.kt` / `LyricParser.kt` 并跑真实样本通过；不是 Android Gradle 全工程编译。
- 真实网络请求验证 `LxMusicResolver.lyricDetailed`：QQ QRC 58 行、酷狗 KRC 63 行；独立 Kotlin + `org.json` 环境，不是 Android 界面。
- 仍未运行 Gradle、未打包 APK、未真机播放/逐字高亮验收。

# 2.7.1 / versionCode 39（Round165 音乐体检与信息卡，2026-12-06，未编译）

## 音源诊断
- `MusicMineScreen` 的「音乐诊断中心」新增「接口与音源体检」：主动检查默认代理 `/cloudsearch`、网易云直连 `/cloudsearch`、QQ/酷狗/酷我搜索、当前播放地址、LX 脚本启用状态。
- 每项显示成功/失败/跳过、延迟、HTTP 状态或返回条数、主机；不展示完整签名 URL。
- 当前播放地址探测复用 `MusicUrlProbe` 的 Range 请求，能直接区分“接口有响应但音频取不到”的情况。

## 歌曲信息卡
- `TrackInfoSheet` 新增：接口模式、缓冲进度、剩余时长、下一首、当前音源健康（成功/失败/平均延迟）。
- 接口模式区分网易云直连与代理，并显示当前真正成功的代理主机；不泄露请求签名。

## 移植
- 参考 MeloX 的 local lyric binding，新增 `MusicLyricBinding`：可从任意目录手动绑定 `.lrc`，SAF 持久授权，优先于同名 `.lrc` 读取；绑定失效自动回退。
- 歌词页「暂无歌词」状态新增「绑定本地歌词 / 更换歌词文件 / 解除绑定」入口。
- 「更多」面板新增「恢复自动歌词」，解除手动绑定后重走同名/在线歌词，避免绑定错文件后无法回退。

## 回归基线
- 本轮只改源码与静态检查，未运行 Gradle、未实机验证；编译仍由用户本地执行。

# 2.7.0 / versionCode 38（Round164 音乐接口升级，2026-12-06，未编译）

## 代理节点
- 旧默认 `netease-cloud-music-api-eta-woad.vercel.app` 实测 503，已替换为 `https://zm.wwoyun.cn`；备用 `https://api.neteasemusic.davidblackcn.online`，只在默认/托管节点间自动切换，自建地址不串第三方。
- 启动时自动把旧的 Vercel 默认地址迁移到新节点；设置页预设同步替换，移除已失效的 GDStudio / RichardLiu 预设。

## 网易云接口
- 搜索：代理 `/cloudsearch` 优先、`/search` 兜底；直连 `/api/cloudsearch/pc` 优先、`/api/search/get/web` 兜底；weapi `/weapi/cloudsearch/get/web` 优先、老 `/weapi/search/get` 兜底。
- 歌单：代理 `/playlist/track/all` 优先、`/playlist/detail` 兜底；直连 `/api/v6/playlist/detail` 优先；榜单同步走 v6。
- 播放地址：代理 `/song/url/v1` 优先、`/song/url` 兜底；直连 `/api/song/enhance/player/url/v1`（带 `encodeType=mp3`）优先、老 URL 接口兜底。
- 解析器同时兼容新版 `ar/al/dt` 与老版 `artists/album/duration` 字段，空结果也会继续走下一层通道，不再被空响应卡住。

## 保留通道
- QQ 搜索已是 `musicu.fcg` 的 `music.search.SearchCgiService`，未降级；酷我、酷狗公开接口当前仍 200，保留现有实现，避免无签名改造反而中断。

## 回归基线
- 本轮只改源码 + 用 curl 验证上游端点，未运行 Gradle、未实机验证；编译仍由用户本地执行。

# 2.6.9 / versionCode 37（Round163 音乐信息标签统一，2026-12-06，未编译）

## 音质/平台标统一
- 新增 `MusicQuality.kt`：`musicQualityTagForBr` / `musicQualityTagForVariants` 统一音质角标口径；母带、SQ、HQ 只在有真实码率/音质类型时出现，128k 和未知码率不再显示。
- 修复网易云代理搜索、榜单、歌单详情只填歌名/歌手不填平台标的问题；这些入口现在统一标“网易云”。
- 修复网易云直连的搜索、榜单、歌单详情、歌曲详情不填音质标的问题；有 `br/bri` 时映射角标。
- 修复 LX 的 QQ/酷狗/聚合搜索结果只填平台标、`qualityTag` 永远为空的问题；从 `qualityTypes` 的 320k / flac / flac24bit 推导 HQ / SQ / 母带。
- 播放页只展示取链实际写入的 `playbackQuality`；没有记录时显示“音质未记录”，不再用“自动音质”冒充实际音质。

## 回归基线
- 本轮只改源码与静态检查，未运行 Gradle/未实机验证；编译仍由用户本地执行。

# 2.6.8 / versionCode 36（Round162 音乐模块增强，2026-12-06，未编译）

## 播放连续性
- 新增全局 `MusicSleepTimer`：睡眠定时从播放页局部状态提升到进程级单例，退出播放页、切到后台仍继续计时；最后 20 秒 ExoPlayer 音量渐弱到 0 再暂停，不再半夜突然静音；取消/到点恢复音量 1.0。
- 播放页底栏「定时」会显示当前定时分钟数，设置后不再是一个看不出状态的无状态按钮。
- 倍速记忆：新增 `MusicPlaybackPreferences.speed`；`setQueue`、队列恢复、音频 `setMedia` 都会沿用上次倍速，切歌/重进 App 不再回到 1.0x；视频仍固定 1x，避免音乐倍速污染视频。
- 耳机拔出/蓝牙断开自动暂停：`MusicPlaybackService` 注册 `ACTION_AUDIO_BECOMING_NOISY`，ExoPlayer 的音频焦点不覆盖这个场景，不补会从外放继续响。
- 用户主动关闭播放时同步取消睡眠定时，避免旧定时器留到下一次播放；本地音乐队列补入专辑名，播放页信息不再缺一块。

## 本地音乐库
- 新增「歌曲 / 歌手 / 专辑 / 文件夹」四种视图，按当前视图分组显示；分组头显示名称与歌曲数。
- 新增排序菜单：标题、歌手、专辑、时长、最近添加；搜索同时匹配文件夹路径。
- 播放队列改为「当前分组 + 排序 + 搜索后的可见列表」，播放器里的上一首/下一首与用户眼前顺序一致。
- 去掉列表顶部重复的 116dp 空白：搜索框、筛选、播放全部按钮在列表外，第一首歌紧接按钮出现。

## 收藏页
- 新增「播放全部」、收藏内搜索（歌名/歌手/专辑）与筛选空态。
- 收藏列表改为按歌曲 id 稳定 key，取消收藏后列表不再因 index 变化而错位。
- 去掉标题与第一首之间叠加的 116dp 空白。

## 搜索页
- 单曲搜索结果行新增收藏心形按钮，与发现页/播放页的收藏状态同源（`MusicFavorites`）。
- 播放页元数据行在当前倍速不为 1x 时显示倍速标签。

## 说明
- 未执行编译；改动集中在 `MediaPlayerScreen.kt`、`MusicLibraryScreen.kt`、`MusicCloudScreen.kt`、`MusicSearchScreen.kt`、`MusicPlaybackService.kt`、`MusicPlaybackPreferences.kt`、`MediaPlaybackRepository.kt`，新增 `MusicSleepTimer.kt`。
- 没有动在线取链、LX 脚本、下载器和账号体系，避免与已有链路互相覆盖。

# 2.6.7 / versionCode 35（Round161 对照 Voyage 阅读器加强，2026-12-06，未编译）

## 对照 Voyage 1.0.17 的阅读器设计
- 反编译确认 Voyage 阅读器核心：`NovelReaderViewModel` 用 `texts` / `loadJobs` / `layoutJobs` 三张表做章节正文、加载任务、排版任务去重；`layoutDispatcher` 固定 2 线程；`prefetchJob` + `lastPrefetch` 维护当前章前后窗口。
- `ReaderChromeKt` 的底栏是悬浮圆角卡片（最大 720dp），带「本章 / 全书」进度口径切换；状态文案有「第 X / Y 页」「本章 N%」「本章正在加载」「已是第一页 / 最后一页」。
- `NovelPageAnim` 五种翻页：仿真 / 覆盖 / 平移 / 滚动 / 无动画。

## 本轮加强
- 阅读器底栏改为悬浮纸卡：10dp 外边距、22dp 圆角、1dp 描边，不再是一条贴底的通栏；正文与底栏之间有呼吸感。
- 底栏新增「本章 / 全书」进度口径：
  - 本章：显示 `第 X/Y 屏 · N%`；
  - 全书：显示 `全书 N%`，拖动进度条直接跨章跳转（本地书按目录锚点，在线书按章节序号）。
- 本地单文档用目录锚点计算真实“本章内进度”，不再拿整篇文档进度冒充本章进度；页眉页脚的「本章 / 全书」百分比同步使用这一口径。
- 下一章预取从“读到 72% 才发起”改为“进入章节 1.2 秒后预取”，到章末时正文缓存已经就绪，不再点下一章才开始等网络。
- 在线书源新增 `ReaderOnlineChapterTextCache`（8 章内存缓存）：退出章节再进入、或预取命中时不再重复读盘/解压。
- 保留上一轮修复：常驻底栏已删除、章末才显示「本章完 · 下一章」、分页 LruCache 4 章、重排版保留旧页。

## 说明
- 未执行编译；改动集中在 `ReaderScreen.kt`、`ReaderHubScreen.kt`、`ReaderModels.kt`、新增 `ReaderOnlineChapterTextCache.kt`。
- 未照搬：Voyage 的章节下载管理器、云进度同步、图片尺寸缓存、五种翻页动画中的“仿真”实现；这些需要单独一轮，当前先做阅读体验和加载速度。

# 2.6.6 / versionCode 34（Round160 阅读器性能与章节导航修复，2026-12-06，未编译）

## 阅读文章时底部常驻「下一章」——移除
- 在线书源阅读浮层删掉常驻底栏（上一章 / 页码 / 下一章），正文不再被一条导航栏长期占高度。
- 章节切换仍保留：最后一页右侧点按进下一章；章末最后页才出现一枚「本章完 · 下一章」小按钮，不再在每页底部显示。
- 连续滚动模式的「本章读完」提示仍在列表末尾，属于章末提示，不是常驻栏。

## 阅读器卡顿 / 加载慢
- `ReaderLegadoPagination` 新增 4 章 `LruCache`：同一章、同一排版参数再次进入时直接复用分页结果，不再重新跑 HTML 解析和全文排版。
- `OnlineChapterPager` 重排版（改字号/行距/主题）时保留旧页面，只在顶部显示一条细进度，不再整屏转圈；新分页完成后再替换。
- 分页后对页码做 `coerceIn`，字号变化导致页数减少时不会停在越界页。
- 打开章节成功后后台预取下一章正文（正文仓库自带章节缓存），点「下一章」少等一次网络。
- 本地阅读器 `ReaderScreen` 初始 `readerChromeVisible=false`：刚进文章是沉浸阅读，不再一打开就看到底部「上一章 / 下一章」面板；点中间才呼出工具栏。

## 交互修复
- 在线阅读页中间点按原来被映射成「返回目录」，一碰就退出章节、重新加载，造成明显卡顿感；本轮改为不退出（顶部栏常驻），左右点按仍翻页，滑到章末才切章。
- 阅读浮层底部加 `navigationBarsPadding`，移除底栏后正文不会压到系统导航条。

## 说明
- 未执行编译；改动集中在 `ReaderHubScreen.kt`、`OnlineChapterPager.kt`、`ReaderLegadoPagination.kt`、`ReaderScreen.kt`。
- 设计对照图：`reports/reference/reader_round160_mock.png`。

# 2.6.5 / versionCode 33（Round159 重复功能加强，2026-12-06，未编译）

## 对照 Voyage 后的重复功能审计
- 逐项对照现有工具与 Voyage 的功能覆盖：计算器、单位换算、文字工具、备忘录、二维码、时钟、日历、文件、图片、阅读器、影音。
- 结论：计算器、备忘录、二维码、时钟、日历、阅读器、影音已经够用；真正偏弱的是「文字工具」和「单位换算」，本轮重点补这两块。

## 文字工具（重写）
- 从「4 个统计 + 3 行零散按钮」升级为 5 个模式：统计 / 转换 / 编码 / JSON / 正则。
- 统计 8 项：字符、不含空格、字数、行数、字节、中文、数字、标点。
- 转换 9 种：大写、小写、首字母大写、反转、去首尾空格、去空行、合并空格、全角转半角、半角转全角。
- 编码 10 种：Base64 编/解、URL 编/解、Unicode 转义/还原、Hex 编/解、HTML 转义/还原。
- JSON：格式化、压缩、转义为字符串、去掉字符串转义。
- 正则：查找全部（最多 200 条）、替换、分组引用、错误提示。
- 结果区支持选中、复制、分享、把结果作为新输入；顶部支持粘贴与清空。

## 单位换算（重写）
- 分类从 6 类扩到 10 类：长度、重量、温度、面积、体积、速度、数据、时间、角度、压力。
- 单位数量从 30 个左右扩到 60+，补市制（里、尺、斤、两）、海里、码、数据单位、角度、压力。
- 交互升级：分类 chips、单位下拉、一键交换、输入即换算、结果复制、1/10/100/1000 常用参考。
- 温度仍走「先转摄氏再转目标」的特判，避免系数直乘出错。

## 说明
- 未执行编译；`TextToolsScreen.kt`、`ConverterScreen.kt` 为整文件重写，旧文件中的 `StatCard`/`convCategories` 已随旧实现删除，无外部引用。
- 设计对照图：`reports/reference/tools_round159_mock.png`。

# 2.6.4 / versionCode 32（Round158 第一批工具移植，2026-12-06，未编译）

## 新增四个纯本地工具（参考 Voyage 的功能形态，代码与素材自写）
- 待办清单 `tool_todo`：添加 / 勾选完成 / 星标重要 / 今天·明天截止 / 全部·未完成·已完成筛选 / 逾期标签 / 清除已完成；JSON 存 `toolbox_todo`。
- 倒数日 `tool_countdown`：日期选择器、最近的日子大卡、按月日徽标列表、今天 / 还有 N 天 / 已过 N 天；JSON 存 `toolbox_countdown`。
- 番茄钟 `tool_pomodoro`：专注 25 / 短休 5 / 长休 15 三档，Canvas 圆环进度，开始暂停重置跳过，完成番茄计入今日；计数存 `toolbox_pomodoro`。
- 白噪音 `tool_noise`：白 / 粉红 / 棕 / 风扇四种实时合成（AudioTrack 流式 PCM），音量滑杆、15/30/60 分钟定时关闭，不落文件不联网。
- 首页工具网格、工具中心、工具索引、全局搜索都按 `toolItems` 自动出现四个「新」标记入口。

## 设计
- 四页统一沿用 `QfTopAppBarBack` + `NativeSurfaceCard` + 分类色的现有设计语言，不引新组件库。
- 设计对照图：`reports/reference/tools_round158_mock.png`。

## 说明
- 番茄钟、白噪音当前为页面内运行，离开页面即停止；后台常驻 / 通知栏控制留到后续 Round。
- 未执行编译，按用户要求先交付源码与设计。

# 2.6.3 / versionCode 31（Round157 工具管理与快捷入口，2026-12-06，未编译）

## 移植 Voyage 的两套入口基础设施
- 新增「工具管理」页：显示 / 隐藏每个一级工具，上下箭头调整首页顺序，星标与收藏同源。
- 隐藏只影响首页、工具中心与工具索引；全局搜索、桌面快捷方式、自动化目标仍可打开。
- 新增「快捷工具」选择器：首页 8 个格子由用户从全部工具里挑，按添加顺序排列，支持搜索、移除、恢复默认。
- 布局与快捷入口存 `toolbox_prefs`：`tool_layout_order`、`tool_layout_hidden`、`quick_tool_routes`，都是 JSON 数组，不引数据库。

## 首页 / 工具中心的联动
- 首页工具网格、分类数量、最近使用、全部工具统计都改为读「可见且有序」的列表。
- 收藏不再打乱用户排好的顺序，只保留星标与「收藏」分类筛选。
- 工具中心新增「布局与入口」卡：工具管理 / 快捷入口 / 工具索引三个入口，并显示已显示、隐藏、快捷数量。
- 工具索引页同步只列可见工具。

## 其它
- `ToolItem` 新增「时钟」一级入口（route `clock`），补上原先只能从工作台进入的缺口。
- 新增路由 `tool_manager`、`quick_tools`；`quick_tools` 加入全屏路由集合。

# 2.6.2 / versionCode 30（编译修复，2026-12-06）

## 编译错误修复（首次真正过编译器）
- `ui/HomeScreen.kt`：补 `import androidx.compose.material.icons.filled.StarBorder`，「最近使用」记忆卡的收藏星形不再 Unresolved reference。
- `reader/ReaderHubScreen.kt`：删除 2378 行处重复定义的简版 `ShelfBookCard(book, onOpen, onDelete)`。两个同名重载会让 Compose 编译器后端在生成 `ShelfBookCard$lambda$4` 时崩溃；`LocalShelfPage` 改为复用完整版并传 `showCollectionActions = false`，两处书架卡样式随之统一。
- `build.gradle.kts`：新增 `composeCompiler { includeSourceInformation.set(false) }`，减少每个 composable 写入的源码位置字符串（只影响编译器报错定位，不影响运行）。
- `gradle.properties`：Kotlin 编译改走独立 daemon（Gradle 2 GB / Kotlin daemon 3 GB），不再使用低内存试验参数。

## 仍未完成
- 本机（4 GB cgroup 上限）编译仍在 `:app:compileDebugKotlin` 触发 `OutOfMemoryError: Java heap space`，未产出 APK；需 8 GB 以上构建机或拆分 `ReaderScreen.kt` 等大文件。

# 2.6.2 / versionCode 30（Round156，2026-12-05，未编译）

## 全局搜索
- 空关键词不再直接铺 300 条索引，改为「搜索起始页」：最近搜索（最多 8 条，去重，可清空）、常用入口 6 个、本机索引概况（按分组计数）。
- 搜索历史在键盘「搜索」动作与点开结果时写入，存 `toolbox_prefs / global_search_history`。
- 有结果时才显示「搜索结果 · n 项」，空关键词不再显示这行与整份索引。

## 源码参考页
- 头部从自绘 Row 换成 `QfTopAppBarBack` + `FeatureHero`：与全局顶栏同规格（8dp / 18dp / 1dp），模块头补回「透明与可追溯」眉标。
- 许可与依赖分组内容不变。

## 口径
- 仅改设计与源码，未执行 Gradle 编译。

# 2.6.1 / versionCode 29（Round155，2026-12-05，未编译）

## 顶栏收口
- 新增 `QfTopAppBarBack(onBack, title, subtitle, backEnabled, actions)`：返回型页面只写一行就能拿到「悬浮条 + 两行标题 + 右侧动作」，不再各写 IconButton 与 Column。
- 全局搜索、通知聚合中心、权限管理、备份与恢复四个全宽 TopAppBar 全部切到这套；`TopAppBar` 直用清零。
- 备份与恢复在生成/恢复期间返回键不可点（backEnabled 跟随 busy）。

## 通知中心
- 顶栏副标题显示未读数；新增汇总卡「还有 n 条没看 / 今天 x 条 · 累计 y 条」。
- 增加「只看未读」筛选，分组标题带条数（今天 · 2），空态区分「没有未读」与「没有历史」。

## 权限中心
- 顶部新增「权限就绪 n / 3」进度卡，待处理项数量直接标红。
- 每张权限卡右侧改为「已就绪 / 待处理」胶囊，授权按钮保持不变。

# 2.6.0 / versionCode 28（Round154，2026-12-05，未编译）

## 首页入口加强
- 快捷入口按分类着色（文件/阅读/媒体补了三档强调色），方块 46→52dp，不再八个同色。
- 「最近使用」从一行小胶囊改成 140dp 记忆卡：分类色块 + 名称 + 说明，横向可滑。
- 分类胶囊带数量（全部/收藏/各分类），顶部三个统计数字可点：全部工具回「全部」、收藏直接筛收藏、最近使用进全局搜索。
- 工具卡收藏点击区从 16dp 图标放大到 30dp；分类色点 + 徽标收进卡片底行，卡片最低 124dp。
- 生活工具的五个二级页（愿望胶囊/现实权衡/每周复盘/成长树/人生时间轴）不再在首页重复铺五张卡，收进「高吸引力生活工具」聚合入口；工具数 36→31。
- 首页空查询只铺一级入口，搜索时仍能命中二级页；工具索引同步只列一级入口。

## 口径
- 本轮只改设计与源码，未执行 Gradle 编译。

# 2.5.9 / versionCode 27（Round153b，2026-12-05，未编译）

## 阅读设置：与设计稿同序
- 面板顺序改为「排版方案 → 主题 → 字号与间距 → 版心与对齐 → 字体 → 翻页与交互 → 其他」，
  与设计稿一致；此前「字体」被压在面板最底部。
- 新增「版心与对齐」分组（左页边距、对齐、段首缩进、页眉页脚收在同一段）。
- 对齐选项从 TextButton 换成与预设一致的胶囊（选中反色）。
- 目录面板标题只显示书名，在线书不再带「· 章节名」后缀。

# 2.5.8 / versionCode 26（Round153，2026-12-05，未编译）

## 阅读器：四档排版方案
- 新增 `ReaderLayoutPreset`：紧凑 15sp/1.35/0.25/16dp、标准 17/1.55/0.45/22、
  舒适 18/1.80/0.55/24、宽松 19/2.05/0.70/26，一次改写字号、行距、段距、页边距。
- 排版面板顶部新增「排版方案」四枚胶囊：命中某档则整枚反色高亮；
  手动拖过任一滑块后显示「已手动微调，未套用任何方案」，不假装命中。
- 方案只改排版，不动主题、字体与翻页方式。

## 阅读器：设置面板分组
- 新增 `ReaderSectionHeader`（3dp 强调条 + 12sp 半粗标题），把长列表切成
  「字号与间距」「翻页与交互」「其他」「字体」四段，减少滚到底找项的负担。

# 2.5.7 / versionCode 25（Round152b，2026-12-05，未编译）

## 阅读器：目录/书签面板与设计稿对齐
- 书签列表补回行间 1px 分隔线（左右各留 22dp），与目录行距一致。
- 搜索条从 56dp 的 `OutlinedTextField` 换成 34dp 纸面填充条（`BasicTextField` + 16dp 图标 + 清除按钮）。
- 头部副行拆成「共 n 章 · 第 x/y 章 · 第 a/b 屏」两段数据，当前章副行只显示「当前位置 · 第 a/b 屏」，
  不再重复章节名。
- 书签副行去掉重复的「第 x 章」，只保留备注与「点击跳转」。
- 面板顶角改为 24dp，与设计稿一致。

# 2.5.6 / versionCode 24（Round152，2026-12-05，未编译）

## 阅读器：目录与书签合成一张纸面面板
- 新增 `ReaderNavigatorSheet`：顶部是书名 + 「共 n 章 · 当前章 · 当前屏」，
  下面是「目录 / 书签」两枚胶囊（带条数），替换原来两个各自为政的底部弹层。
- 目录项改为「强调条 + 等宽序号 + 标题」；当前章三重标记（左侧 3dp 强调条、
  9% 底色、"阅读中"胶囊），并在其下补一行「当前位置 · 第 x/y 屏」（对齐 Readest 的当前章节提示）。
- 长章节名最多两行换行显示，不再截断；搜索框改为无边框纸面填充样式。
- 书签项不再显示「字符位置 12847」，改为「章名 + 备注 + 点击跳转」；
  目录与书签共用同一面板，仅切胶囊，少一层入口。
- 单文档 TXT 的“当前章”按「最后一个已越过的章节起点」推算，不再永远不命中。

## 阅读器：在线章节跟随内置字体族
- `OnlineChapterPager` 解析 `preferences.fontFamily` 并传入分页与两处 `ReaderPaginatedSurface`，
  `LaunchedEffect` key 增加 `fontFamily`，切字族后在线章节同步重排（导入字体文件仍只作用于本地书）。

## 清理
- 删除已无调用方的 `ReaderJumpSheet`、`BookmarkListSheet`、`progressLabel`；
  阅读进度计算上提为 `readerChapterProgress / readerPageNumber / readerPageTotal`，底栏与目录面板同源。

# 2.5.5 / versionCode 23（Round151，2026-12-05，未编译）

## 阅读器：纸面条状 chrome
- 顶栏/底栏由「悬浮圆角卡片」改成整宽纸面条：贴边、同色、1px 分隔线，
  正文区不再被两块浮岛切碎；章节标题提到 15sp / SemiBold。
- 底栏去掉常驻 Material Slider 与重复的进度小字，改成
  「‹ 上一章 ｜ 第 x/y 屏 · n% ｜ 下一章 ›」单行 + 3dp 手绘细进度条，
  进度条可点按拖动直接跳页（Canvas + pointerInput，圆点仅 4.5dp）。
- 底栏动作保持四格：目录 / 书签 / 朗读 / 排版，与微信读书的四格工具栏同构。

## 阅读器：内置字体族
- `ReaderPreferences` 新增 `fontFamily`（SYSTEM / SERIF / SANS / MONO），
  与已有 `fontUri`（导入 ttf/otf）互补：无字体文件时也能一键换阅读气质。
- 排版面板新增「字体族」四档胶囊，按钮文字本身用对应字族预览；
  切换后写入偏好并触发重分页（`customTypeface` 已在重排 key 列表内）。
- 两处偏好存储（单书 / 全局默认）同步新增 `font_family` 字段。

## 阅读器：页眉页脚
- 页码改为 `03 / 12` 定宽写法，字距 0.04em。
- 页眉分隔线由通栏 1px 缩成标题下方 2.6 字宽短刻度，页脚同理右对齐，
  不再有一条横线把纸面切成两段。

## 说明
- 本轮只改代码与设计稿，未执行 Gradle 构建；设计对照图见
  `reports/reference/reader_round151_mock.png`。

# 2.5.4 / versionCode 22（Round150，2026-12-05，未编译）

## 首页重做
- 顶部合成一张品牌卡：问候语 + 日期 + 天气胶囊 + 公告/设置 + 三项统计（全部工具 / 收藏 / 最近），
  替掉原来的「今日概览卡 + 功能横幅 + 四格指标 + 双快捷栏」四层重复装饰。
- 工具列表改成两列网格，每格含分类色图标、名称、一行说明与状态标签；一屏可见入口从 3 个提到 6～8 个。
- 新增分类筛选条（全部 / 收藏 / 计算 / 文本 / 文件 / 媒体 / 阅读 / 生活 / 测量 / 设计 / 系统 / 数据 / 成长）。
- 最近使用改成横向胶囊，快捷入口改成 4×2 图标阵列，搜索框并入页首。

## 主题配色加强
- 浅色背景由近白 `#F9FAFC` 退到 `#F3F5F9`，卡片纯白+投影，层次不再糊成一片。
- 深色背景压到 `#0B0E12`、卡片抬到 `#15191E`，`onSurfaceVariant` 降为 `#AEB8C3`，夜间不再整屏发灰。
- 卡片描边透明度 0.52 → 0.42，去掉多余 tonalElevation，改用投影分层。
- 新增 `qfMix()` 公开混色工具，供页面做品牌渐变。

## 设置信息补全
- 版本号改为读已安装包（`versionName` + `longVersionCode`），修掉关于页一直显示 v2.3 / versionCode 5 的问题。
- 关于卡片新增：版本号（含 debug/release）、设备架构（SUPPORTED_ABIS）、数据原则。
- 「版本公告」副标题同步用真实版本号。
- 关于卡片底部新增「源码参考与使用」整宽按钮。

## 新增「源码参考与使用」页
- 路由 `open_source`，入口在设置 → 关于；分组列出本项目许可（AGPL-3.0）、源码级集成的上游
  （Legado GPL-3.0 / LocalSend Apache-2.0 / YunX AGPL-3.0 / MeloX GPL-3.0）与基础框架、界面媒体、解析网络三类依赖，
  每条标注许可证、用途、是否移植、仓库链接。
- 末尾附「保留署名 / 修改披露 / 按需联网 / 免责」四条使用说明，与仓库 THIRD_PARTY_NOTICES.md 对齐。

## 图标改用「关于清风工具箱」里那张
- 启动图标改成 `ic_app_mark` 的图形（三条风线 + 卷尾 + 勾 + 叶），不再是工具箱剪影。
- 路径照原矢量重渲染，笔画加粗 1.42 倍，48px 下仍能分辨；底色取关于页卡片实际显示的 `#00ADC2`。
- 五档密度方形/圆形、自适应前景 432、单色层 432、`ic_qf_logo` 512 全部换成这张。

## 去掉重复的启动加载页
- 原因：Android 12+ 系统启动画面（`windowSplashScreenAnimatedIcon`）之后，`MainActivity`
  还会再叠一个自绘的 `EntrySplash`（图标 + 名称 + 三个点），于是连续出现两个加载界面。
- 处理：删除 `EntrySplash` 及其 `AnimatedVisibility`、`showEntry` 计时逻辑，系统图标撤走时
  第一帧就是主界面。
- 系统启动画面背景统一成 `#00ADC2`，图标指向 `@mipmap/ic_launcher`；图标自带青底，
  与背景同色后只看见白色风线，不会出现一个突兀的方块。

# 2.5.3 / versionCode 21（Round148 + Round149，2026-12-05）

## 新图标
- 重做启动图标：青绿渐变底 + 白色工具箱剪影（提手、盖缝、锁扣、抽屉线），
  不再用旧的「风线 + 小白块」拼贴。
- 补齐自适应图标：`mipmap-anydpi-v26`（背景 + 前景）、`mipmap-anydpi-v33`（加 monochrome 主题图标），
  传统启动器走各密度 `ic_launcher.png` / `ic_launcher_round.png`（48/72/96/144/192）。
- 启动页 Logo 换成同一张 512 图标，不再用旧的风线 vector。
- 清单 `android:icon` / `android:roundIcon` 改指 `@mipmap/ic_launcher`、`@mipmap/ic_launcher_round`。

## 翻页文字重叠、主题一黑一白
- 翻页重影：`ReaderPageTurnSurface` 每页原来只有透明图层，两页同时在屏时字会叠字。
  现在每个页面层与阴影层各自铺满 `background`，覆盖翻页真正遮住下层。
- 主题割裂：新增 `ReaderThemeScope(theme)`，把 `MaterialTheme` 整体切到纸面配色，
  夜间主题下排版面板、目录、弹窗、按钮不再冒浅色底板。
- 新增 `ReaderSystemBars(background)`，状态栏/导航栏底色跟随纸面，退出还原。
- `ReaderScreen` 删掉重复的 `bg/fg/chrome` 三连 `when`，统一取 `readerPalette`。

# 2.5.3 / versionCode 21（Round148，2026-12-05）

## 翻页文字重叠、主题一黑一白
- 翻页重影：`ReaderPageTurnSurface` 的每一页原来只是透明图层，靠父容器铺底。
  跟手或 240ms 过渡时前后两页同时绘制，后一页的字会透到前一页上。
  现在每个页面层、阴影层各自铺满 `background`，覆盖翻页才真正遮住下层。
- 主题割裂：只换纸面颜色不够，`MaterialTheme` 仍是 App 那套浅色，
  夜间阅读时排版面板、目录、弹窗、按钮会冒出一块浅色底板。
  新增 `ReaderThemeScope(theme)`，把 Material 配色整体换成纸面配色
  （深纸面走 `darkColorScheme`，浅纸面走 `lightColorScheme`，强调色统一为棕/琥珀）。
  正式阅读器、在线章节浮层、在线排版面板都套上了这一层。
- 系统栏：新增 `ReaderSystemBars(background)`，进入阅读时把状态栏/导航栏底色刷成纸面，
  退出还原，夜间主题顶部不再横一条浅色边。
- `ReaderScreen` 里重复的一份 `bg/fg/chrome when` 删掉，统一取 `readerPalette`。

# 2.5.2 / versionCode 20（Round147，2026-12-05）

## 在线章节 pager 接入全局阅读设置
- `OnlineChapterPager` 改为接收 `ReaderPreferences`：主题、字号、行距、段距、字距、页边距、
  段首缩进、两端对齐、页眉页脚、翻页方式全部跟着全局设置走，改完自动重新分页。
- 新增 `ReaderPalette`：主题到「纸面 / 正文 / 控件」的单一映射，`ReaderScreen`
  与在线 pager 共用；以后再补主题不会再各写一份 `when`。
- 在线阅读浮层的顶栏与底部章节条改用同一套配色（纸页主题下不再是默认深色控件）。
- 顶栏 `A− / A+` 保留，新增「排版」入口，直接复用 `ReaderSettingsSheet`
  （六主题色卡、字号、行距、段距、字距、页边距、对齐缩进、翻页方式、亮度朗读）。
- 在线章节也支持上下滚动模式：`pageTurnMode = VERTICAL_SCROLL` 时按页排成列表。
- 每本书的在线阅读偏好按 `bookUrl` 单独保存，换书不串味。

# 2.5.1 / versionCode 19（Round146，2026-12-05）

## 书源在线章节：正文显示成 HTML、只能上下滑
- 根因：`ReaderHubScreen` 的 `CustomSourceReaderOverlay` 把章节正文按空行切段后丢给 `Text`，
  正文里的 `<p>`、`</div>`、`<div class="con">` 被当成普通字符原样显示；
  容器是 `LazyColumn`，所以只能上下滑。
- 新增 `OnlineChapterPager`：走 Legado 分页引擎（HTML 分支解析标签成段落），
  跟手覆盖翻页，左右 30% 点按翻页、中间点按呼出目录，页眉页脚显示章节名/页码/进度/时间/电量。
- 章末继续后翻自动进入下一章，章首继续前翻回到上一章。
- 旧的分段 `Text` 与 `SelectionContainer` 从该浮层移除（选中复制在正式阅读器 `ReaderScreen` 里仍可用）。

# 2.5.0 / versionCode 18（Round145，2026-12-05）

## 阅读界面重做（对照 GitHub 上游 Legado）
- 页眉页脚：章节名、页码、本章进度、全书进度、时间、电量，画在正文裁切区之外；
  开启时正文上下内边距同步加宽，字不会被压住；可在排版面板关掉。
- 顶栏从 5 个等权图标收成「返回 / 书名+章节+字数+预计时长 / 昼夜 / 搜索」，
  书名与章节两行排版，信息层级分开。
- 底部两条横带合并成一块面板：上一章 · 本章进度滑杆 · 下一章，下方
  「目录 / 书签 / 朗读 / 排版」四个入口，图标加文字、点击区加宽。
- 排版面板重写：6 个主题色卡（跟随/纸页/羊皮/护眼/夜间/纯黑）、字号 A-/A+ 步进、
  行距、段距、字距、页边距、对齐与缩进、页眉页脚开关、翻页方式 chips，
  亮度与朗读速度收进独立卡片，末尾「恢复默认」。
- 新增排版参数并接入 Legado 分页引擎：`paragraphSpacing`（段距，按行高倍数）、
  `letterSpacing`（字距，按字号倍数）；两者都参与测量、断行与分页 revision。
- 新增主题 `SEPIA`（羊皮）与 `GREEN`（护眼），`ReaderTheme` 全链路补齐分支。

# 2.4.2 / versionCode 17（Round143，2026-12-05）

## 阅读页正文显示成“代码”
- 根因：2.4.1 为保留章节内联排版，把 `<head>` 里的样式重新拼成 `<style>…</style>` 前置到正文，
  而纯文本通道（`extractPlainText`）在解析前只清 `script`、不清 `style`，于是整段 CSS
  （`color:`、`font-size`、`background:` 等）被逐行当成正文排版，看上去就是一页代码。
- `ReaderHtmlPagination.extractPlainText()` 清理列表补 `style, head, meta, title, link`。
- `cleanContentForReader()`：整段二次转义（`&lt;p&gt;…`）先解一层实体再判定 HTML，
  避免把 `<div>`、`<p>` 原样当正文显示；空样式块（无 `{`）直接丢弃。
- 章节截断改为落在最后一个 `>` 边界，避免 `class="…` 这类半截标签残片进入正文。
- 新增 `ReaderContentSanitizerTest` 4 个用例：内联 CSS、脚本/head、转义标签、空样式块。

# 2.4.1 / versionCode 16（Round142，2026-12-05）

## 阅读器：搜索不全 / 目录只有一节 / 正文 404
- 搜索按 `{{page}}` 自动翻页（最多 3 页）并按书籍地址去重合并；单页结果上限 24→60。
- 聚合搜索预算 15s→30s、并发 2→3、书源上限 30→60，超时也保留已完成结果。
- 目录规则补齐 Legado 默认值：chapterName 缺省 `text`、chapterUrl 缺省 `href`；
  修复“只写 chapterList 的书源把全部章节当无地址丢弃，最后只剩 1 节”的缺陷。
- 新增通用目录兜底：规则解出 ≤1 节时，从目录页按“第N章/序章/番外/Chapter N”找最大链接容器。
- 正文请求默认补 `Referer`（书源未声明时用书籍页），修复部分站点 403/404。
- URL 规范化：`&amp;`、首尾引号、换行、协议相对地址 `//host`。
- HTTP 错误信息带 host/路径与成因提示（404 指向目录规则、403 指向 Referer/Cookie）。

## 云枢网盘分享：网页访问
- 新增明文 HTTP 网页通道（独立随机端口），二维码编码 `http://IP:端口/s/<访问码>`。
- 新增 `CloudLanWebPage`：单文件、零外部依赖的浏览页面，支持目录浏览、面包屑、
  文件下载、访问码失效时手动补输。
- 访问码支持查询参数 `t`/`token`、`X-Share-Token`、`Bearer`；TLS 通道仍要求 Bearer。
- “本机共享”页新增“网页访问”卡片：地址展示、复制、二维码。
- TLS 通道的 `/` 由 404 改为返回同一页面（手动信任证书时可用）。

# 2.4.0 / versionCode 15（Round141，2026-12-05）

## 启动器图标与设置页图标不一致
- 新增 `res/drawable-nodpi/ic_qf_launcher.png`（512×512，青底 + 白色风线 + 方块，与品牌一致）。
- `AndroidManifest.xml` 的 `android:icon` / `android:roundIcon` 与 `MainActivity` 的
  `android:icon` / `android:roundIcon` 全部统一指向该 PNG，桌面与“设置 → 应用”读同一资源。
- 保留各密度 mipmap PNG 作为 widget/旧入口兜底，但不再作为桌面图标入口。

## 日志系统（应用内 catlog）
- 新增 `core/log/QfLog`：8000 条内存环形缓冲 + 2MB×5 文件滚动落盘 + 单线程写盘队列，
  业务侧调用不阻塞主线程；`AppLogger` 全部转发到 QfLog，历史调用点零改动接入。
- 新增 `LogcatBridge`：`logcat --pid=<自身>` 持续捕获本进程全部输出（含系统/三方库），
  5000 行缓冲；ROM 禁止时明确提示“不可用”并回退应用日志。
- 新增 `LogGuard`：未捕获异常现场快照（环境 + 全部线程栈 + 最近日志 + logcat + 内存）、
  主线程卡顿看门狗（>1.5s 记 W 并附主线程栈）、Activity 生命周期/配置变更/内存压力记录、
  debug 下 StrictMode 违规记录。
- 新增 `LogAnalyzer`：等级计数、高频 tag、重复报错聚合、最近错误摘要。
- 新增 `LogExporter`：一键打包 zip（环境、全部日志、崩溃、运行缓冲、logcat、线程、诊断）。
- 新增 `LogConsoleScreen`（设置 → 日志控制台）：控制台 / 应用日志 / 崩溃 / 分析 / 设备 五个标签，
  支持等级过滤、关键字搜索、暂停跟随、清空、导出。

# 2.3.9 / versionCode 14（Round140.3，2026-12-05）

- 彻底绕开自适应图标解析：移除 mipmap-anydpi-v26 自适应 XML，启动器图标直接使用
  各密度 PNG（mdpi 48 / hdpi 72 / xhdpi 96 / xxhdpi 144 / xxxhdpi 192）。
- 目标：部分 OEM 启动器对 AdaptiveIconDrawable 解析失败时不再回退到系统机器人图标。

# 2.3.8 / versionCode 13（Round140.2，2026-12-05）

- 启动器仍显示系统机器人图标：自适应图标前景/背景从矢量改为位图 PNG + 纯色背景，
  规避部分 OEM 启动器解析矢量自适应图标失败后的默认图标回退。
- 图标前景重新导出为 432×432 RGBA，安全区内加粗描边；背景统一 #00A6B7。

# 2.3.7 / versionCode 12（Round140.1，2026-12-05）

- 修复应用图标缺失/空白：移除 Android 13+ 的 monochrome 单色层（细线剪影在主题图标下几乎不可见，
  部分启动器会渲染成空白），回退到 v26 彩色自适应图标。
- Android 12+ 启动画面改用自带底色的 `ic_app_mark`，避免自适应图标在部分 OEM 上显示空白。
- 云枢局域网共享通知改用 `ic_notification` 剪影图（自适应图标不能作为通知小图标）。

# 2.3.6 / versionCode 11（Round140，2026-12-05）

- 全面缺陷检查（lint 76 errors / 954 warnings）并修复 11 类真实问题：跟手翻页逐帧重组、
  章首/章末空白、跨章动画标记残留、启动 Logo 动画未生效、组合期写音乐主题、Media3
  opt-in、RestrictedApi 按键覆写、组件 orientation、预览配置读取、共享 SimpleDateFormat。
- 新功能：音量键翻页（阅读设置可关，220ms 防连击）；跨章跟手翻页；预测性返回。
- UI：Android 12+ 启动画面（深色不闪白）、状态栏/导航栏透明统一。
- 性能与体积：翻页位移下沉到 graphicsLayer/draw 阶段；ABI 拆分，arm64 包 178 MB，
  universal 219 MB；排除未使用的 BouncyCastle PQC 资源。

# 清风工具箱 v2.3 更新日志

原始版本记录日期：2026-11-13  
本次源码变更记录更新至：2026-12-05（Round138）  
应用版本：2.3.4（versionCode 9）  
初始升级基线：v2.2 Round102；当前候选源码基线：v2.3 Round134（基于 Round133）

## 阅读器翻页动画补齐 Round138（2026-12-05）

- 新增覆盖翻页、平移翻页两种模式（对照 Legado `CoverPageDelegate` / `SlidePageDelegate` 的位移关系），阅读设置里可直接切换；默认仍是点击翻页。
- 覆盖动画带 30dp 渐变阴影，240ms 过渡；点击热区与左右滑动对两种新模式同时生效。
- 说明：排版/分页（`ReaderPaginator`）、仿真翻页（`IosCurlPageStack`）、页码进度此前已是 Legado 移植/对齐实现，本轮补齐的是缺失的两种动画模式。
- 版本提升到 2.3.4（versionCode 9）。

## 严格 LocalSend 兼容接收模式 Round137（2026-12-04）

- 接收页新增“严格 LocalSend 兼容模式”开关：开启后由移植的 `LocalSendServer` 独占 53317，关闭 TLS 与断点续传，用于和官方 LocalSend 客户端按标准 v2.2 互通；关闭时仍是原来的增强服务端。
- 切换会重启接收服务，开关期间禁用；端口占用或 `/info` 自检失败自动回退增强模式并在状态栏提示。
- 标准模式落盘走 `MediaStore.Downloads/Download/QingfengShare`，完成后清除 `IS_PENDING`；中断或摘要不匹配时删除半截文件。
- 用户拒绝改为 403（204 只表示无文件），避免发送端误判完成；落盘句柄按 `sessionId:fileId` 隔离。
- `:localsend-core` 单测增至 15，总计 40/40。版本提升到 2.3.3（versionCode 8）。

## 接收端移植与底层回环自检 Round136（2026-12-04）

- `:localsend-core` 新增接收端：`LocalSendServer`（info / register / prepare-upload / upload / cancel，PIN 四态、Content-Length 与 chunked）+ `IncomingTransferManager`（会话白名单、一次性 token、8 GiB 单文件与 32 GiB 会话上限、SHA-256 校验、10 分钟过期、取消语义）。
- 新增 8 个真实 socket 单测：注册、双文件往返、PIN 401→200、错误 PIN 拒绝、chunked 解码、截断请求 403、取消清会话、进度到达 100%。`:localsend-core` 合计 13/13。
- 新增 `LanShareSelfTest`：App 内启动移植服务端（127.0.0.1 随机端口），用移植客户端发 256 KB 并比对 SHA-256，再验证 PIN 重试；入口在“文件快传 → 接收 → 底层协议自检”，单机即可验收。
- EPUB 完整渲染失败时回退到移植的 `EpubBook`（spine + 目录 + 纯文本），加密或异常 OPF 的书籍不再直接报错。
- 版本提升到 2.3.2（versionCode 7）。

## 阅读器与文件传输底层移植 Round135（2026-12-04）

- 新增 `:reader-core` 模块，从 Legado 社区 fork `dlgt7/legado` 移植本地书解析：TXT 分章算法（规则打分 + 字符区间 + 超长拆分）、26 条内置目录规则、EPUB OPF/NCX/nav 目录与锚点截取、编码探测（BOM/UTF-16/UTF-8/GB18030），不再依赖 Room/AppConfig/epublib/icu4j。
- 新增 `:localsend-core` 模块，从 `mouse233/localsend-kotlin`（Apache-2.0）移植 LocalSend v2.2 协议：常量、`DeviceInfo` 可空载荷校验、`PinAuthenticator`、`prepare-upload → PIN → upload → cancel` 客户端状态机（`SendFile.openStream` 取代 `Uri`，OkHttp 可注入）。
- 阅读器目录面板改用移植后的分章规则；EPUB 目录标题来自 NCX/nav 并在正文中定位锚点。`LocalBookContent` 新增 `chapterTitles`。
- `LanShareService` 的端口/组播/端点路径统一取自 `LocalSendProtocol`；公告载荷先经 `LocalSendJson.parseDevice` 严格校验再建连。
- 修复 `mergeExtDexDebug` 的 gson 重复类：`app/libs` 排除 `gson-*.jar`，改用 Maven `gson:2.10.1`。
- 单测：`:reader-core` 6/6、`:localsend-core` 5/5、`:app` 19/19；`:app:assembleDebug` 通过。

## 可构建基线与 JVM 测试起步 Round134（2026-12-03）

- 移除 `gradle.properties` 中硬编码的 `android.aapt2FromMavenOverride=/opt/android-sdk/build-tools/35.0.0/aapt2`，避免在 Windows/macOS 或其他 SDK 布局上构建失败；AAPT2 由 Android Gradle Plugin 自动解析。本机如确需覆盖，写在 `~/.gradle/gradle.properties`，不进入工程。
- 新增 `app/src/test/java/com/toolbox/allinone/` 三组 JVM 单元测试：`UpdaterVersionTest`（版本比较、预发布、非法版本回退）、`ReaderSourceResponseDecoderTest`（BOM、GBK、gzip、zlib/raw deflate、压缩/解压上限、未知编码）、`MusicLogSanitizerTest`（URL、Authorization、token、Cookie、换行注入脱敏）。`app/build.gradle.kts` 增加 JUnit 4.13.2 测试依赖。
- 新增 `.github/workflows/android-ci.yml`：JDK 17、Android SDK 36、Gradle 9.0.0（通过 `gradle/actions/setup-gradle` 安装），执行 `:app:assembleDebug` 与 `:app:testDebugUnitTest`，上传 debug APK 与测试报告。
- 新增 `BUILD.md`（环境、构建、单测、Lint、Release 签名、常见错误）与 `.gitignore`（排除 `local.properties`、签名材料、`build/`、`.gradle/`、Python 缓存）。
- 首次真实编译暴露并修复：Kotlin 2.4 将 `kotlinOptions` 视为错误，迁移到 `kotlin { compilerOptions }`；App 与 `feature-yunx` 的 `WRITE_EXTERNAL_STORAGE@maxSdkVersion` 冲突，App 清单加 `tools:replace`；Room 2.6.1 的 KSP 处理器在 Kotlin 2.4 下处理 `suspend` + `Unit` 的 `@Query` 抛 `unexpected jvm signature V`，Room 升级到 2.8.5、App Room 注解处理由 KAPT 迁移到 KSP；另修复 11 个从未编译过的源码错误（`ExploreEntry` 字段访问、Reader 局部函数前向引用、`takeLast` 用在 Set、缺失 `Locale`/`JSONObject`/`fromJsonObject` 导入、`TextView.setTextIsSelectable`、`Intent.data` 被外层同名字段遮蔽等）。
- `feature-yunx` 的 `AppDatabase` 开启 `exportSchema`，schema 输出到 `feature-yunx/schemas/`，为迁移回归提供依据；未修改任何 Entity、DAO、迁移或下载任务数据。首次构建已生成 `24.json`。
- 本轮不修改业务逻辑、UI、传输协议、Room Entity/DAO、YunX 下载 URL 或旧任务数据；不提升版本号；无用户可见变化，未改应用内公告。
- **实测**：`:app:assembleDebug` 通过（JDK 17.0.21.1 / Gradle 9.0.0 / SDK 36），产出 约 220 MB debug APK；`:app:testDebugUnitTest` 通过，19/19，0 失败。真机、双设备、真实账号未执行；`:app:lintDebug` 已执行但未通过（80 errors/950 warnings）。

## 视频直链离线下载与 AI 交接文档 Round133（2026-12-03）
- 视频播放器播放设置新增“下载到本机”，通过 Android `DownloadManager` 保存至 `Movies/清风影厅/`；下载请求在 IO dispatcher 创建，返回系统任务 ID。
- 仅接受经过现有 `isHttpUrl()` 安全规则校验的渐进式单文件媒体，扩展名白名单为 MP4/M4V/MKV/MOV/WebM/AVI/TS/3GP/MPEG/MPG；拒绝本地媒体、HLS/DASH manifest 和未知扩展名。
- Request header 配置限制 8 KiB、最多 32 项、单值最多 4 KiB；校验头名称、非法换行并拒绝 Host/Content-Length/Connection/Transfer-Encoding/Range。继续使用 `headersForVideo()` 的同源凭据限制。
- 允许计量网络、禁止漫游，系统通知管理完成状态。本轮不增加应用内下载任务中心，不支持 HLS/DASH 分片/合并、DRM 或转码。
- Round133 视频下载源码契约 16/16；播放器布局 12/12、Round42 视频 IO 13/13、Round51 导航 6/6、阅读/视频动效 12/12、Round66 UI 18/18、阅读/视频 UI 回归 11/11。完整工程质量门禁结果见 `reports/ROUND133_VALIDATION_20261203.txt`。
- 新增 `docs/AI_DEVELOPMENT_MASTER_GUIDE.md` 与 `docs/AI_HANDOFF_ROUND133.md`；历史 Round 记录移动到 `reports/history/`，移除过期的一次性 patch 脚本和 javac 参数临时文件。Android Gradle 编译、APK 和真机验收由用户执行，本轮未运行。

## 天气数据源诊断与缓存状态优化 Round132（2026-12-02）
- 天气设置新增只读连通性测试，针对当前编辑中的 Provider 配置发起一次实时天气请求，展示来源、耗时、HTTP 状态与备用源结果；不保存配置、不覆盖 API Key，不并发请求完整天气六个接口。诊断消息对密钥和完整 URL 脱敏。
- 天气加载结果携带实际 Provider 来源、备用源标记、分项请求降级和数据源不支持项。主页按实际来源展示归属；主源失败后使用 Open-Meteo 时明确标注回退。小时/逐日/AQI/官方预警/生活指数失败与数据源本身不提供分别显示；接口返回成功但无预警与预警接口不可用保持区分。
- 缓存保存诊断元数据，旧缓存缺少诊断字段时继续兼容；显示上次成功天气及缓存时间。没有接入尚未完成的 MET Norway，没有改变现有 Provider 凭据槽位、许可策略和定位授权流程。
- Round132 天气诊断专项 20/20、定位回归 13/13、播放/天气/闹钟回归 31/31、Round58 首页天气/小组件/文件回归 16/16、Round131 文件安全 13/13；全项目静态门禁 XML 151/151、Kotlin 463、资源引用错误 0、重复路由 0。`WeatherModels.kt`、`WeatherService.kt`、`WeatherCache.kt` 通过 Kotlin 1.9 独立源层编译（使用轻量 Android/JSON stub，非 Android SDK/Compose 编译）。Round70 组合脚本 22/23，其中一个 Reader 终端锚点断言在 Round130 基线也存在，不属于天气变更。按用户分工，本轮未运行 Gradle、APK 或真机测试。

## 文件管理器目录统计与 ZIP 创建安全增强 Round131（2026-12-02）
- SAF 目录属性统计新增 10,000 个条目、128 层深度、2 GB 累计字节预算，递归过程检查协程取消并拒绝重复目录引用；超限/Provider 读取错误在 UI 显示原因，busy 状态由 finally 保证复位。
- ZIP 创建新增 10,000 个条目、128 层深度、2 GB 实际读取字节预算，校验 Provider 声明大小与流式实际字节数；保留私有临时文件、完成后再写 SAF 目标和失败清理。
- ZIP 解压既有路径穿越、条目数、单文件和总量限制保持不变；没有改变 SAF 授权范围、复制/移动逻辑或用户文件删除策略。
- Round131 专项 13/13；Round48 10/10、Round59 定向检查通过、Round60 23/23、Round61 15/15、Round62 18/18，Round123/122/124/125 文件传输回归通过。全项目静态门禁 XML 151/151、Kotlin 463、重复路由 0、资源引用错误 0、错误 0、警告 0。用户负责本地 Android 编译，本轮未运行 Gradle、APK 或真机测试。详见 `reports/ROUND131_FILE_BROWSER_SAFETY_20261202.md`。

## YunX 八平台转存目录选择清风化 Round130（2026-12-02）
- 夸克、迅雷、百度、139、UC、123、115、光鸭八个平台的转存目录二级步骤，统一显示实时目标路径和当前目录下的子文件夹数量；路径随面包屑导航与目录加载状态同步。
- 内嵌目录列表启用清风文件类型标签和细描边；目标位置摘要、提示文案和文件夹数量标签补齐简体中文、繁体中文、英语、法语、日语资源。
- 仅在 `embeddedInToolbox=true` 时展示，独立 YunX 默认关闭。保留原目录 ViewModel、目录 ID、进入/返回/重试操作与 `ResolveViewModel.saveToCloud` 执行调用；未改分享文件模型、账号凭证、下载 URL、旧下载记录、Room schema 或迁移。
- Round130 源码契约 45/45，Round129 15/15、Round128 13/13、Round127 10/10、Round126 15/15、Round106 42/42、Round105 17/17；Android 全工程编译、APK、真机与真实网盘转存验收尚未完成。详见 `reports/ROUND130_YUNX_SAVE_DESTINATION_20261202.md`。

## YunX 解析结果与取链界面清风化 Round129（2026-12-02）
- 清风内嵌的解析结果页增加平台来源与当前目录摘要；文件列表按目录、图片、视频、音频、文本、文档、压缩包、安装包显示轻量类型标签，并为条目添加细描边。
- 下载直链弹窗增加来源平台、直链/HLS 类型和已知文件大小展示；原始 URL 仍按原值显示及复制，开始下载仍走原 ViewModel 调用链。
- 展示调整仅在 `embeddedInToolbox=true` 启用，独立 YunX 不变。未修改 ShareFile、DownloadLink、DownloadTaskEntity、旧下载记录、原始下载 URL、Room schema 或迁移，不新增 URL 字段加密。
- Round129 UI 契约 14/14；Round128 13/13、Round127 10/10、Round126 15/15、Round106 42/42、Round105 17/17，静态质量门禁通过。Android 编译仍因 Gradle Wrapper 下载时 DNS 失败未启动，未生成 APK，也未做真机/真实网盘验收。详见 `reports/ROUND129_YUNX_SHARE_DETAIL_20261202.md`。

## YunX 下载任务状态与进度卡片优化 Round128（2026-12-02）
- 清风内嵌下载任务卡片增加状态徽标，区分等待、下载、暂停、失败、完成和合并中；可计算时显示进度百分比。失败原因、实时速度、剩余时间和原有操作入口继续保留。
- 文件夹组与组内子任务在内嵌模式下统一圆角和细描边，独立 YunX 模式保持原样。
- 本轮只调整 Compose 展示层，不修改下载状态机、队列、暂停/继续/重试/删除逻辑，不改下载 URL、DownloadTaskEntity、旧记录、Room schema 或迁移。
- Round128 专项契约与历史回归通过；Android 编译、APK、真机 UI 和真实网盘下载验收未完成。详见 `reports/ROUND128_YUNX_DOWNLOAD_STATUS_CARDS_20261202.md`。

## YunX 解析、账号与下载工作区清风化 Round127（2026-12-01）
- 清风内嵌解析页增加分享链接解析说明卡；剪贴板提示、提取码识别、解析触发和详情页流程不变。
- 账号页增加“网盘账号中心”说明区；平台登录、账号管理、排序、多账号与云盘浏览继续复用 YunX 原有实现。
- 下载页空状态和任务列表状态均增加“下载任务”说明区；暂停、继续、重试、删除、批量操作与任务调试保持原有行为。
- 新展示仅在 `embeddedInToolbox=true` 时启用，独立 YunX 模式保持原外观。未修改下载直链字段、旧任务记录、Room schema/迁移或账号凭证。
- Round127 UI 契约 10/10；Android 全工程编译、APK、真机 UI 与真实网盘验收未完成。

## YunX 工作台接入清风原生 Compose 页面 Round126（2026-12-01）
- 网盘解析路由现在直接在清风主 Activity 的 Compose Navigation 内渲染 `feature-yunx` 的 `MainScreen`，不再额外启动 YunX `MainActivity`。内嵌模式继承清风全局主题，顶栏显示清风品牌名称、当前工作区并提供返回入口。
- 取消内嵌场景下重复的 YunX 首次介绍引导；解析、账号、下载、设置页面仍由既有 YunX 模块提供，未重写业务核心。原 YunX Activity 与深链别名继续保留，兼容外部分享和下载通知。
- 不修改原始下载 URL、音视频 URL 字段、旧任务数据、Room version 24 或数据库迁移；未新增下载 URL 字段加密。未修改音乐、视频、LocalSend 与云枢传输。
- Round126 入口检查 17/17、YunX 集成检查 42/42、Round107 分享识别 JVM smoke 通过，231 个 Android XML 解析通过。Gradle Wrapper 下载原有分发包时遇到 `UnknownHostException: mirrors.cloud.tencent.com`，Gradle 未启动；未生成 APK，未做真机 UI 和在线网盘验收。
- 详见 `reports/ROUND126_YUNX_QINGFENG_COMPOSE_EMBED_20261201.md`。

## 云枢断点续传与 LocalSend 核心复核 Round125（2026-12-01）
- 已知长度的云枢下载现支持客户端断点续传：把已接收数据保存在应用私有目录，重试使用 HTTP `Range`，验证 `206`、`Content-Range` 与文件总长度；若远端不支持 Range，则安全重启完整下载。
- 检查点由设备地址/端口/证书指纹/文件 ID/大小/修改时间绑定，保留完整文件 SHA-256，不持久化配对访问令牌。完整暂存文件必须通过长度和摘要校验后，才复制到用户 SAF 目标。最多保留 5 份，7 天后清理。未知长度文件不支持续传。
- 服务端仍在每次请求响应头前完整读取共享文件计算 SHA-256；这是内容变更检测所需的当前实现，但会增加每次重试的 I/O 与启动等待。
- LocalSend 仍是 Kotlin 原生核心：IPv4/IPv6 发现/注册、单/多文件/文件夹、多设备并发、接收审批、取消、进度、SHA-256、设备信任、历史；清风自有续传扩展仅在对端声明能力且 mTLS 可信时启用，不属于 LocalSend v2.2 标准端点。真实设备互传和官方客户端版本互通仍待验收。
- Round125 源码契约 18/18、纯 Kotlin/JVM resume smoke 13/13；Round122 长度契约、Round124 SHA-256 和 Round123 LocalSend 核心契约通过。Android 全工程编译及真机验收未完成。

## 云枢下载 SHA-256 内容完整性校验 Round124（2026-12-01）
- 云枢服务端在响应前计算 SAF 文件完整 SHA-256，并通过 `X-Content-SHA256` 返回；客户端对下载流计算摘要，和服务端值进行常量时间比较。
- 缺少/格式错误的摘要、内容不匹配均作为失败；只有长度与 SHA-256 校验均通过后才 flush 输出流并向界面报告成功。失败后沿用 Round122 的 SAF 清理尝试。
- 服务端为获得响应头中的摘要，需要先完整读取文件一次再开始传输；大文件会产生额外 I/O 和启动延迟。当前不支持客户端断点续传，IPv6 与真实双设备验收仍待完成。
- SHA-256 Kotlin/JVM smoke 5/5；Round124 源码契约 7/7；Round122 长度 smoke 8/8；Round104 云枢与 Round95 静态契约继续通过。Android 全工程编译未完成。

## LocalSend 核心协议原生实现 Round123（2026-11-30）
- 清风快传入口切换到现有 Kotlin `LanShareService` + Compose `FileShareScreen`，不再通过反射查找 Flutter Activity，也不等待 AAR 构建。云枢目录共享继续作为另一个独立模式。
- 保留 LocalSend v2.2 核心发现/注册/文件发送接收端点、接收审批、取消、进度和 SHA-256 校验；清风快传只保留文件发送、接收审批、取消、进度、设备信任和历史；聊天、浏览器分享页面、远程 APK 列表/导出接口已从快传服务层移除。
- 删除 Flutter Add-to-app / AAR prepare 与 finalize 脚本、MethodChannel Host Activity 模板、Flutter manifest/theme 模板和固定 Flutter/Rust 工具链说明。上游仅保留 `packages/core` 协议参考、Apache-2.0 许可证与来源说明；不包含完整 Flutter App、Dart/Rust FFI 桥接、CLI 或上游服务器程序。它不是应用构建依赖。未加入 Boom。
- 新增 `tools/test_round123_localsend_native_core.py`，并将 Round95/96/103/104 的过时 AAR/Flutter 静态断言改为原生核心接入契约。真实 LocalSend 双设备互通仍待真机验收，不把静态检查当成互通结果。
- 详见 `reports/ROUND123_LOCALSEND_NATIVE_CORE_20261130.md`。

## 云枢下载完整性校验 Round122（2026-11-30）
- 云枢下载客户端改为只接受完整 HTTP 200 响应，并交叉核对目录元数据文件大小、HTTP Content-Length 和实际接收字节数。对端文件在浏览后发生变化、HTTP 声明长度不一致或传输提前结束时均报告失败。
- 下载失败时尝试通过 SAF `DocumentsContract.deleteDocument()` 清理本次创建的不完整目标文件；若 Provider 不支持删除或清理失败，明确提示用户检查目标文件。
- 本轮只做字节长度完整性校验，不声称已做 SHA-256 文件内容校验；未完成断点续传、IPv6 和真实双设备测试。LocalSend Flutter AAR 是当时的集成路线；Round123 已取消该路线，改为 Kotlin 原生核心实现。
- Round122 源码契约 11/11，独立 Kotlin/JVM 长度校验 smoke 8/8；Round104 云枢 26/26、Round95 云枢 31/31、Round103 LocalSend 22/22。历史 Round110–121 阅读器回归均通过；离线质量门禁 XML 151/151、Kotlin 460 文件扫描、重复路由 0、资源引用错误 0、warnings 0。
- Android 编译重新尝试仍在 Wrapper 下载 Gradle 9.0.0 时遭 `mirrors.cloud.tencent.com` DNS `UnknownHostException` 阻断，Gradle 未启动。未修改镜像；无 APK 或设备验收。详见 `reports/ROUND122_CLOUD_LAN_DOWNLOAD_INTEGRITY_20261130.md`。

## 阅读器核心书源链路收尾 Round121（2026-11-30）
- 在线书源诊断改为调用实际打开书籍使用的 `loadBook()`，分开报告书籍详情、目录和首章正文；详情结果包含书名、作者和封面解析状态。
- 章节正文请求调整为先确认书源启用状态，再执行登录/Cookie 检查；停用书源不再发起认证请求。
- 多书源聚合搜索修正 15 秒超时提示，区分部分结果、超时无结果和搜索结束但存在不可用书源的情况。
- Round121 专项源码契约 8/8；Round120 报告中的 19 个阅读器历史回归入口在本轮重新执行均通过。静态契约检查不能替代真实网站验收。
- Round121 没有完成 Android 全工程编译、APK 或真机测试；真实第三方书源端到端验收仍需在设备上运行在线诊断。未修改 Gradle 镜像，应用仍为 v2.3 / versionCode 5。

## 阅读器 HTTP 响应兼容 Round120（2026-11-29）
- 新增统一有界响应解码器，供普通书源 HTTP 与 Rhino `java.ajax` 使用；字符集覆盖 BOM、HTTP charset、书源显式编码、HTML meta / XML declaration 和 UTF-8 回退；压缩覆盖 gzip、zlib deflate 与 raw deflate。
- Round120 解码器纯 Kotlin/JVM smoke 8/8，19 个阅读器回归入口通过。未执行真实站点网络验收。
- Gradle Wrapper 下载原配置 Gradle 分发包时因 `mirrors.cloud.tencent.com` DNS `UnknownHostException` 中止；未进入 Android 工程编译，无 APK 或真机验收；没有修改镜像源。

## 阅读器核心书籍详情与目录链路 Round119（2026-11-29）
- 搜索结果打开后统一执行书籍详情和目录加载，详情字段包括书名、作者、简介、分类、字数、最新章节、更新时间、封面与目录地址。
- 详情页与目录页相同时复用同一响应；详情和目录共用 Legado AnalyzeRule 与 Reader Rhino 规则上下文；保留 `listChapters()` 兼容入口。
- Round119 专项契约 16/16。未对真实书源网站执行在线搜索/详情/目录/正文端到端验收。

## Round118 公告补充：网盘解析与阅读器近期功能（2026-11-22）
- 用户公告补充说明 Round105–Round107 的网盘解析集成：独立解析入口、YunX 原生解析/账号/下载/设置工作台、分享链接识别和提取码交接，以及上游已有的目录、媒体预览、批量下载、队列、并发与断点续传等能力。
- 用户公告补充说明 Round108–Round117 阅读器累计更新：Legado 书源兼容、Rhino 独立执行、本地 HTML/EPUB 图文、分页/Curl、跨页/跨章节选择、批注导入导出、登录脚本、持久化 Cookie、动态请求、规则编辑和分阶段诊断。
- 以上是既有版本迭代的累计功能说明，不代表 Round118 本轮重新修改了 YunX 或阅读器核心；批注云端实时同步及真实站点登录验收仍未完成。

## 关于页面、公告中心与启动更新检查 Round118（2026-11-22）
- 设置页“关于”重构为“工具箱”和“作者”两栏：工具箱一栏使用现有 `ic_launcher_round`，补齐产品介绍、核心模块、应用包名、最低 Android 版本、技术栈和真实 GitHub 项目仓库入口；作者一栏单独使用现有 `author_avatar.jpg`，展示作者名称及 Coolapk/GitHub 主页。素材没有重新绘制或互换，图片职责按用户要求归位。
- 公告中心改为独立最新公告卡片 + 可展开历史公告列表；标题、日期、最新标识、历史详情和底部“全部标记已读”操作分层，首页与设置页共用同一公告列表与已读状态。
- `Updater` 增加 `Available / UpToDate / Failed` 三类结果，网络失败不再与无更新共用 `null`。手动检查可明确区分仓库版本落后于本地版本的情况。Release / APK URL 仅接受 HTTPS GitHub 官方域名，版本比较采用 SemVer 风格数字段与 prerelease 优先级（例如 `2.3.0-rc.1 < 2.3.0`）。
- 自动更新检查改为 Activity 每次 `ON_RESUME` 时重新访问 GitHub latest Release API；仅当远端版本高于已安装版本才显示更新弹窗，同一 Release 在当前进程内只弹一次，重新启动应用仍会重新检查，避免从外部下载页返回后重复弹窗。无更新/网络失败不干扰首屏。弹窗展示当前版本、最新版本、Release 标题和更新说明；如 Release 有 APK 资产则打开下载，否则进入 Release 页面。
- 公开仓库 `qingfengOfficial/qingfeng-kit` 当前 latest Release 为 v2.2（截至本轮查询），低于本地源码 v2.3。因此启动检查已接入，但不会把旧版 v2.2 当作可升级版本弹窗；需要仓库发布高于本地的版本才会触发提示。此轮没有替用户发布 GitHub Release。
- 应用版本仍为 v2.3 / versionCode 5；没有更改 Gradle 镜像、音乐/视频 UI、阅读/音乐 JS 引擎边界、YunX/LocalSend/云枢业务、下载 URL 字段或下载数据结构。
- 用户可读更新公告见 `reports/history/root-legacy/ROUND118_UPDATE_NOTICE_20261122.md`；实现与环境边界见 `reports/ROUND118_ABOUT_ANNOUNCEMENTS_STARTUP_UPDATE_20261122.md` 和 `reports/ROUND118_VALIDATION_20261122.txt`。本轮已实际尝试 Android Gradle 编译，但 Wrapper 下载阶段因 `mirrors.cloud.tencent.com` DNS UnknownHostException 失败，Gradle 未启动；不得把静态检查或离线 smoke 说成 APK/真机验收。

## 跨章节选区、书源登录与动态请求 Round117（2026-11-22）
- 阅读器选区模型从当前章 `IntRange` 升级为 `ReaderTextAnchor(chapterIndex, charOffset)` 双端点；UTF-16 offset 兼容 Legado 章节位置。视口级长按、分页边缘自动翻页和纵向自动滚动现在可在相邻远程章节间延伸；跨章选区按当前章节投影局部范围，复制文本从最多 64 章的有界文本缓存重建，超出缓存/章数边界时不返回不完整拼接文本。
- 跨章批注存储为一个起止章节/偏移记录；每个涉及章节均可加载和绘制；旧版单章本地 JSON 与导出格式仍兼容读取。批注可跨设备手动导入/导出并按 ID 合并，最新编辑优先，同时间戳删除墓碑优先；没有云端实时同步。系统文本选择入口使用原生 Android `TextView.textIsSelectable` 面板，系统选择手柄在面板中可用；Canvas 分页上仍是自绘端点手柄，没有将原生 SelectionActionMode 直接叠加到 measured glyph 画布。
- 新增逐书源 `ReaderPersistentCookieStore`，采用 Android Keystore AES-GCM 加密存储 Cookie jar，sourceId 作为 AAD；按 domain/path/secure/hostOnly/expiry 规则过滤，并显式将仅含 Expires 的日期转换为剩余 Max-Age（若同时存在则 Max-Age 优先），书源 HTTP fetch 与阅读专属 Rhino `java.ajax` 共用 CookieStore。重定向逐跳接收 Set-Cookie，跨主机不转发显式 Cookie/Authorization。凭据保存必须由用户主动勾选，只存书源登录字段，经独立 Keystore AES-GCM 且 sourceId 绑定；可在登录页清除凭据。
- 新增常见 Legado `loginUi` 表单解析和文本/密码/选择/开关/动作按钮，支持 `loginUrl`/`loginJs`/`loginCheckJs`；当检查脚本判定会话失效且已有用户选择保存的凭据时自动执行登录刷新。通用验证码、短信/邮件、图形挑战和网站私有签名等复杂流程仍需来源脚本自行完成，不能保证任意站点免配置登录。
- 新增书源可视化规则字段编辑（基本、搜索、详情、目录、正文、发现、登录）及高级 JSON 双模式；修改只更新已识别字段，未知字段保留，`bookSourceUrl` 不在视觉表单中变更。新增真实在线诊断：点击后依次请求测试搜索、首条书籍目录与首章正文，分别生成阶段结果/错误；这是按需访问真实来源的主动操作，不在导入时自动运行。
- 仍有边界：跨章选择文本最多保留 64 章的工作集；原生选择目前是独立 TextView 选择面板，不是 Canvas 文本的原生浮动手柄；批注同步是手动 JSON，不是网络实时同步；可视化编辑覆盖常用规则字段，复杂规则仍可在高级 JSON 模式编辑；任意登录站点的验证码/多步流程需适配。没有真实站点登录回归和设备触摸测试。
- 验证结果见 `reports/ROUND117_READER_CROSSCHAPTER_LOGIN_COOKIE_RULES_DIAGNOSTICS_20261122.md`、`reports/ROUND117_REGRESSION_TESTS_20261122.txt` 与 `reports/ROUND117_FINAL_VALIDATION_20261122.txt`。纯 Kotlin/JVM 仅验证跨章 offset 模型；源码契约不代替 Android API/Compose 编译。Android `:app:compileDebugKotlin` 在 Gradle Wrapper 下载既有 Gradle 9.0.0-all.zip 阶段因 `mirrors.cloud.tencent.com` DNS `UnknownHostException` 失败，Gradle 未启动，无 APK、无真机验收；未更换镜像。
- 阅读 Rhino 与音乐 QuickJS 继续隔离；未改音乐/视频 UI、YunX、LocalSend、云枢；不新增下载直链加密、不迁移旧下载任务、不改变下载 URL 字段结构。版本仍为 v2.3 / versionCode 5。

## 跨页连续选择与边缘自动滚动 Round115（2026-11-21）
- 将长按/拖动选区识别从每个 `ReaderPaginatedSurface` 移至 ReaderScreen 阅读视口级 pointer router。原先 gesture coroutine 绑定 `page.id/layoutRevision`，当页面被替换时容易跟随子页面销毁；现在选择 pointerInput 不依赖当前分页索引，在 LazyColumn 可见 item 变化和固定页 index 自动翻转时保留同一触点流。页面绘制宿主只负责绘制共享选区，不再重复注册长按手势。
- 选区命中按当前 `LazyListState.layoutInfo.visibleItemsInfo` 的 item index/offset 反算页内 Y，再用页高将超出页边界的坐标映射到相邻 measured page。固定分页模式始终命中当前页面，跨页则沿左右边缘停留触发自动翻页，防止把屏幕垂直越界误当成固定页切换。
- 纵向模式将选区拖到视口上下边缘时启动受限速度的自动 `scrollBy` 循环；每轮滚动后根据固定的视口指针位置重新映射当前可见测量页和 UTF-16 字符端点。指针抬起/取消、换书时取消滚动循环和锚点状态。
- 固定分页/横向滑动/iOS Curl 模式将选区拖到左右边缘停留后，按相邻页方向调用现有翻页路径，等待页索引实际提交，再把选区延伸至新页边界；首末页无目标时停止。Curl 监听额外检查长按时间，即使手势消费的事件先后顺序不同，也会在开始 Curl move 前结束未识别的翻页样本，避免选择与页面翻转争抢。
- 同一时刻只在当前选区端点所在页显示复制/批注/翻页工具栏与批注列表，避免 LazyColumn 多个可见页重复显示。保留旧的手动前/后一页扩展控件作为补充操作。共享范围仍按完整章节 UTF-16 offset 重建复制文本与批注引用。
- 新增纯 Kotlin `ReaderSelectionMath`：包含跨页 Y 映射、UTF-16 区间合并、边缘方向判定和自动滚动步长限幅。新建 Round115 source-contract 与 JVM smoke 测试。
- 当前边界：尚未实现 Android 系统级选择句柄、拖动跨章节选择和批注同步；自动滚动/自动翻页的实际手感、OEM pointer dispatch 与 Curl/GPU 组合仍需真机验收。JVM smoke 只验证数学模型，不替代 Compose pointer integration 测试。
- 验证：Round115 源码契约 20/20；`ReaderSelectionMath` 独立 Kotlin/JVM 编译与 smoke 19/19；Round114 SAF/纵向 24/24、Round113 HTML/EPUB 29/29、EPUB ZIP 夹具 12/12、Round112 HTML 39/39、Round111 绘制 33/33、Round110 Curl 16/16、Round109 书源 14/14、阅读/音乐隔离 10/10。离线质量门禁扫描 Kotlin 453 个文件、XML 151/151、重复路由 0、资源错误 0、警告 0；`AppVersion.kt` 使用最小 `SharedPreferences` 接口桩通过 Kotlin 编译。Android `:app:compileDebugKotlin` 再次在 Wrapper 下载 `gradle-9.0.0-all.zip` 阶段因 `mirrors.cloud.tencent.com` DNS `UnknownHostException` 失败，未进入 Gradle 启动，无 APK、无真机验收。
- 不更改音乐/视频、YunX、LocalSend、云枢传输；不新增下载直链加密、不迁移旧下载任务、不改变下载 URL 字段结构；不修改 Gradle 镜像。应用版本仍为 v2.3 / versionCode 5。

## SAF 本地图片、EPUB 内部导航与纵向图文 Round114（2026-11-21）
- 本地 HTML/XHTML 阅读设置新增按书籍关联图片目录。用户通过 `ACTION_OPEN_DOCUMENT_TREE` 明确选择目录后，保存只读 persistable grant；重新选择/替换/取消关联时释放旧 grant，避免遗留目录授权。读取前同时验证 URI authority、已持久化读取权限和 `DocumentsContract` tree/document ID 祖先关系，只在授权树目录内逐级查找允许的图片类型，不解析网络路径、绝对 URI 或目录穿越。
- SAF 相对图片以有界流复制到应用私有 cache：最多 40 张、每张 6 MiB、总计 24 MiB。缓存路径被限制在本书私有根目录内，再作为受信任本地图片源交给既有 HTML measured-page / Coil 绘制层。部分 DocumentsProvider 若不兼容 `DocumentsContract` 文档 ID 或无法持久授权，会跳过相对图片而不扩大读取范围。CSS `url()` 背景资源仍未支持。
- 新增纯 Kotlin `ReaderSafAssetPath`，独立测试目录树归属和相对路径规范化。EPUB spine 内部章节链接、脚注和回链统一重写为 `qfreader://anchor/...`，把目标 `id` / `a[name]` 映射为章节 UTF-16 offset；锚点解码保留 URL fragment 中的字面加号，点击后留在本地阅读器内定位。
- 纵向模式现在也运行 Legado measured-page 分页，并用 `LazyColumn` 逐页复用 `ReaderPaginatedSurface`，图片、富文本、装饰、链接和批注不再退回纯 `Text`。点击链接根据实际可见页项计算页面局部坐标；阅读进度、书签位置、恢复定位和滑块从 `LazyListState` 读取，并按当前可见页内的实际滚动 Y 坐标选取字符锚点。修复纵向模式末页继续加载分段文本/下一章、首端返回上一章，以及 SAF 图片目录设置卡片重复显示的问题。
- 另修复 Round113 历史公告中未转义的物理换行，统一改为 Kotlin 字符串转义，避免历史公告破坏源文件语法；发布说明补充 Round112 演进与其 HTML/CSS 子集边界。
- 当前边界：纵向图文以测量页为单元排列，不是浏览器式无限流式 reflow；跨页选区仍通过相邻页扩展按钮合并范围，不是手指连续拖动自动跨页；SAF 尚未在多个真实 DocumentsProvider / Android 设备上实测；EPUB 仍不支持完整 CSS、字体、背景图和媒体覆盖。远程外链仍仅在用户点击后允许 HTTP/HTTPS。
- 验证：Round114 源码契约 22/22；`ReaderSafAssetPath` + `ReaderEpubPathResolver` 独立 Kotlin/JVM 编译与 smoke 13/13；Round113 本地 HTML/EPUB 回归 29/29、EPUB ZIP 夹具 12/12；Round112/111/110/109 和阅读/音乐隔离回归分别 39/39、33/33、16/16、14/14、10/10；离线质量门禁 Kotlin 452 个文件、XML 151/151、重复路由 0、资源错误 0、警告 0。源码契约/JVM smoke 不等于真实 Android SAF、Coil、Compose 或真机交互测试。
- Android `:app:compileDebugKotlin` 在本轮重新尝试，Gradle Wrapper 下载原有 `gradle-9.0.0-all.zip` 时仍因 `mirrors.cloud.tencent.com` DNS `UnknownHostException` 中止，未进入 Gradle 启动，无 APK、无真机验收。未修改 Gradle 镜像；未改音乐、视频、YunX、LocalSend、云枢；不新增下载直链加密、不执行旧下载任务迁移、不改变下载 URL 字段结构。应用仍为 v2.3 / versionCode 5。

## 本地 HTML/EPUB 图文与交互补全 Round113（2026-11-21）
- 本地 HTML/XHTML 加载现在保留原始安全标记，继续进入 `ReaderHtmlPagination` 的同一套 measured-block 管线；纯文本提取与分页共用解析器生成的 UTF-16 字符/图片占位符偏移。为 file:// 来源传递基准 URI，并只允许限定在源文件同目录内的本地图片；SAF 单文件 content:// 不扩大授权，未取得树授权时不访问相邻资源。
- EPUB 读取 `META-INF/container.xml`、OPF manifest/spine，按 spine 顺序组织 XHTML，不在有 spine 时把 EPUB3 nav 页混入正文；只加载每个章节实际引用的本地 CSS link 和内嵌 style，不再把包内所有 CSS 无差别叠加到每章。相对图片资源经包路径解析后提取到应用私有缓存，并重写为受信任的 file URI。
- EPUB ZIP 读取加入条目数量与展开总量限额，并分别约束 XHTML/OPF、CSS 和图像大小；路径解析拒绝绝对路径、盘符路径、NUL 和目录穿越。远程章节与本地 HTML 也保留 base URI，补上 head 内联 CSS 传递。
- 页面链接从 measured text/image 位置取回，点击交由阅读页父级路由处理，避免内部指针监听器吞掉翻页热区；仅允许显式点击 HTTP/HTTPS 外链。跨页选区通过前/后页控制扩展章节 UTF-16 offset，批注可编辑、删除并以 JSON 分享导出；数据仍为应用私有 SharedPreferences 明文，不加密。
- 添加上游 Legado 提供的 EPUB 2/3 语义夹具（保留 GPL-3.0 许可来源说明）及独立路径解析 JVM smoke。EPUB2/3 夹具覆盖 OPF spine、CSS link、相对图片，EPUB3 还包含 nav 页面；不把夹具结构检查冒充 Android 文件加载测试。
- 明确未完成：SAF 单文件 HTML 的相对兄弟资源访问需树 URI 授权适配；EPUB 内部 fragment 脚注/目录跳转、CSS `@import`/`background-image url()`、完整字体/媒体覆盖和全部 EPUB 规范仍未实现；跨页选区当前通过相邻页操作扩展，不支持手指连续拖跨页；垂直滚动仍沿用旧纯文本布局，图文完整展示目前以固定分页/Curl 模式为准。
- 验证：Round113 源码契约检查与 EPUB 夹具结构检查结果见 `reports/ROUND113_READER_LOCAL_HTML_EPUB_20261121.md`；路径解析核心独立 Kotlin/JVM 编译及 smoke 通过。Round112/111/110/109 和阅读/音乐隔离回归重新执行；质量门禁扫描 450 个 Kotlin 文件，XML 151/151、重复路由 0、资源引用错误 0、警告 0。Android `:app:compileDebugKotlin` 仍在 Wrapper 下载既有 Gradle 9.0.0 阶段遭 `mirrors.cloud.tencent.com` DNS `UnknownHostException` 阻断，未进入 Gradle 启动、无 APK、无真机验证。
- 不改音乐、视频、YunX、LocalSend、云枢；不新增下载直链加密、不执行旧任务迁移、不改变下载 URL 字段结构，不修改 Gradle 镜像。应用版本仍为 v2.3 / versionCode 5。

## Legado HTML/CSS 正文到分页链路 Round112（2026-11-21）
- 远程书源 `ruleContent.content` 使用 `@html` 时，`readChapter` 与 `readBook` 保留清理后的 HTML 片段；普通纯文本仍沿用旧清理路径。根据章节最终响应 URL 解析图片/链接相对地址，并将常见 `data-src` / `data-original` / `data-lazy-src` 等懒加载属性提升为 `src`。
- 阅读正文缓存签名增加 `:reader-html-v2` 版本后缀，避免 Round111 及更早版本已经压平的旧缓存继续命中，导致页面绕过新的 HTML 渲染链路。
- 新增 `ReaderHtmlPagination`，通过 Jsoup 构建有界 HTML 片段，移除脚本、表单、嵌入文档、媒体和 SVG/Canvas 等非阅读元素；解析常见块级结构、列表序号、表格单元、行内图片/独立图片、Ruby、sup/sub、锚点语义、旧式 font 属性、内嵌 style 的基础 CSS 选择器和行内样式。
- CSS 子集包括颜色、背景色、字体族/字号/字重/斜体、下划线/删除线、line-height、文本对齐；图片宽度支持 px 与百分比。HTML 图片仅接受受限 HTTP(S) 地址或 2 MiB 内的非 SVG data image，并过滤 localhost、私网/链路本地/保留地址。该 DNS 检查是客户端防护，不等同于网络层隔离或 DNS rebinding 完全防护。
- `<br>` 与 `<pre>` 的换行作为独立硬换行簇保留，扩展 `ChineseLineBreaker` 与字形簇处理；固定分页屏幕改走 `paginateContent`，HTML 转换结果进入既有 Legado `ReaderPaginator` measured blocks，Curl 快照继续共用 `ReaderPaginatedSurface`。
- 当前仅是常用 HTML/CSS 子集，不是完整浏览器排版：外部 CSS、完整 margin/padding/盒模型、复杂 flex/grid 布局、背景 `url()`、可点击链接动作仍未接入；本地 HTML/EPUB 加载路径仍旧压平为文本；跨页连续选区、批注编辑/导出和真实书源站点验证仍待后续。
- Round112 专项静态契约测试 39/39；实际 `ChineseLineBreaker` + `ReaderLayoutMath.clusterGlyphs` JVM 换行 smoke 3/3；HTML 适配器使用最小 Android/Jsoup/Legado 接口桩完成 Kotlin 语法编译。Round111/110/109/阅读音乐隔离回归分别 33/33、16/16、14/14、10/10；离线质量门禁 XML 151/151、Kotlin 449 文件扫描、重复路由 0、资源错误 0、警告 0。以上不等于真实 Jsoup DOM 测试或 Android 全工程编译。
- Android `:app:compileDebugKotlin` 实际尝试仍在 Wrapper 下载原有 Gradle 9.0.0-all.zip 时因 `mirrors.cloud.tencent.com` DNS `UnknownHostException` 中止，未进入 Gradle 启动、未生成 APK、无真机渲染/网络图片测试。未修改 Gradle 镜像；未改 YunX/LocalSend/云枢；不新增下载直链加密、不迁移旧下载任务、不改变 URL 字段结构。
- 应用仍为 v2.3 / versionCode 5；源码候选增量，不代表正式发布。

## Legado 阅读绘制体系第一轮 Round111（2026-11-21）
- 将清风固定分页与 Curl 快照共用的 `ReaderPaginatedSurface` 从基础文字/线条绘制扩展为 `ReaderPage` 元素绘制宿主：支持图片元素异步加载、行内图片按比例布局、字体路径/字体族/字重/斜体、阴影、删除线、原生与自定义下划线、背景色/边框、Ruby 注音及强调装饰。
- 为 Review、Action、RoleCast、BgmScene、Spacer、ParagraphMarker、Rule 等页面元素补充绘制路径；支持搜索命中、已有选中状态、页眉页脚、提示图标样式、分隔线和书签徽章。绘制层先画选区/批注背景，再绘制文字，避免高亮遮住字形。
- 加入长按后拖动文字选择，使用 Legado 章节 UTF-16 偏移串联当前页面的 glyph 元素；支持复制选中文字。
- 新增书籍/章节隔离的本地批注存储与 UI：保存引用文本及备注、绘制正文标记、打开本章批注列表和删除记录。数据存于应用私有 SharedPreferences JSON，不上传、不加密；Curl 快照在批注增删后触发缓存版本刷新。
- 新增 Round111 专项静态契约测试 33/33；Round110 Curl 接线 16/16、Round109 书源回归 14/14、阅读/音乐隔离 10/10 均通过；离线质量门禁 XML 151/151、Kotlin 448 文件扫描、重复路由 0、未解析资源 0。
- 文字背景图接入上游 `ReaderNineSliceLayout` 九宫格绘制与 `BitmapShader` 平铺，并保留居中缩放/裁剪适配；但完整 HTML/富文本到 measured-page 元素的端到端转换、跨页连续选择/系统选择手柄、批注编辑和导出、所有阅读装饰细节尚未全部接入，不宣称完整移植 Legado `ReaderCanvasSurface`。
- Android `:app:compileDebugKotlin` 实际尝试仍在 Wrapper 下载既有 Gradle 9.0.0-all.zip 时因 `mirrors.cloud.tencent.com` DNS `UnknownHostException` 中止，未进入 Gradle 启动、未生成 APK、无真机图像/批注测试。未修改镜像源；未改 YunX/LocalSend/云枢模块，不新增下载直链加密或旧任务迁移。
- 应用仍为 v2.3 / versionCode 5；本轮只更新阅读绘制、批注、测试和公告源码，不表示正式发布。

## YunX 网盘解析集成完善（Round107，2026-11-21）
- 工具箱入口的平台识别改为直接调用 YunX `ShareLinkParser`，避免入口层与上游解析器的来源列表、分享 ID 格式和提取码规则漂移。
- 分享链接快捷解析继续保留原始 YunX 识别 URL；媒体或未识别输入保留完整文本交给 YunX 原生解析页。
- 修复手动修改提取码时 URL 旧码优先的问题：深链现在移除旧 `pwd/pass/passcode/password` 参数，并按平台使用 `pwd`（115 使用 `password`），显式输入码优先。
- 新增 YunX「解析 / 账号 / 下载 / 设置」四个快捷入口，点击后直接打开内嵌 YunX 对应原生 Tab。
- 不重写 YunX 主工作台 UI、账号体系、下载管理或预览逻辑；清风工具箱页面仅承担入口、粘贴和快捷导航。
- 按用户要求，不新增下载直链字段加密、不增加旧下载任务加密迁移，也不改变 Room 数据库版本与下载 URL 字段结构。
- 增加 Round107 JVM 冒烟与静态检查：14 种上游分享格式、提取码、误识别防护、深链编码及四个 Tab 跳转。
- Android Gradle 编译仍受项目现有 Gradle 镜像域名 DNS 失败阻断；本轮没有生成 APK，不宣称编译或真机验收通过。


## Round110 公告与范围更新（2026-11-21）
- 更新应用内公告历史：将 Round110 设为最新公告，汇总 Legado 分页、Curl 实时手势和书源兼容重构进展。
- 公告明确列出当前验证边界：独立核心与静态检查通过不等于 Android 全工程编译或真机验收；Gradle Wrapper 仍受既有镜像 DNS 问题阻断。
- 按用户明确要求，本轮不新增加密改造：不加密下载直链、不执行旧下载任务加密迁移、不改变下载 URL 字段结构。
- 应用版本仍为 v2.3 / versionCode 5；本次仅更新公告与变更记录，不代表正式发布或 APK 已构建。

## Legado iOS Curl 手势翻页接入 Round110（2026-11-21）
- 将清风阅读页 iOS Curl 输入从点击触发自动折页扩展为手指拖动：通过 Compose `awaitEachGesture` 获取真实触点、稳定 pointer ID 与事件时间，交由 Legado `CurlPan` 识别方向，再调用原版 `CurlControl` 更新折页几何。
- 松手后按原版释放方向与建议速度决定完成翻页或回弹；只有 settle 完成且目标页仍存在时才提交页索引，避免动画未结束就切页。
- 新增水平主轴门控，垂直主导的斜向移动不会误触发横向卷页；已识别的卷页仍持续接收全部移动样本。
- 增加边界页能力门控、双指介入取消回弹，以及 Compose 输入协程被取消时的事务回收；点击左右热区与中心显示/隐藏工具栏行为继续保留。
- 修复 Compose 触点 ID 与 Legado `CurlPan` Down 事件之间原先固定使用 pointer 0 的不一致；Down/Move/Up/Cancel 现使用同一个实际 pointer ID。
- `IosCurlTurn.reset()` 清理旧 pan/sample；手动 begin 会先暂存当前触点锚点和 recognizer，再安全重建动画状态，避免清理旧手势后丢失本次手指位置。
- 书源运行逻辑本轮未改动；重新执行旧新版 Legado 书源映射、导入宽容策略、搜索请求、目录/正文读取、Rhino 会话和音乐隔离共 78 项回归，全部通过。
- 测试结果：CurlPan 方向/边界/多指/斜向门控 smoke 10/10；清风侧 Curl 接线静态检查 16/16；`IosCurlTurn` 与原版几何/控制核心在最小 Compose Runtime/协程桩下 Kotlin 编译通过。此类桩编译不是 Android 全工程编译。
- `:app:compileDebugKotlin` 再次在 Gradle Wrapper 下载 `gradle-9.0.0-all.zip` 时因 `mirrors.cloud.tencent.com` DNS `UnknownHostException` 中止，未启动 Gradle，也未生成 APK；未改 Gradle 镜像。手势尚无真机触摸/帧率/GPU 验收。
- 完整 Legado `ReaderCanvasSurface` 的富文本、图片、选区、批注、页眉页脚等体系仍未完整迁移；本轮只完成实时 Curl 输入与事务硬化。详见 `reports/ROUND110_READER_TOUCH_CURL_20261121.md`。

## Legado MD3 阅读器分页核心迁移 Round108（2026-11-21）
- 以用户上传的 `legado-with-MD3-main.zip` 为参考源码，从上游复用 `ReaderPaginator`、`ChineseLineBreaker`、字形簇测量、页面模型及布局数学等核心文件；9 个 Kotlin 核心文件逐字节与上传源码一致。
- 新增清风 Android 字体测量适配器，将现有章节文本转换为上游 measured-block 模型，并调用 Legado 分页器生成真实页面与 UTF-16 字符锚点。
- 固定分页模式（点击热区/左右滑动）切换为真实分页；连续滚动保留清风原实现。字号、行距、边距、缩进、对齐和可视区域变化时重新分页并按字符锚点恢复。
- 保留清风现有书架、书源导入/执行、在线搜索、章节目录、Rhino 书源引擎、阅读进度、书签和 TTS 链路；不与音乐 QuickJS 或 YunX 混用。
- 保留上游 GPL-3.0 LICENSE 与来源说明；未复制 JKS/Google Services 等密钥材料。
- 独立 Kotlin/JVM 核心及适配器测试通过：`READER_ADAPTER_SMOKE_OK pages=7 glyphs=2040 lastOffset=2277 orphanClosers=0`。该测试使用最小 Android/Compose 接口桩，不等于 Android 工程编译或真机测试。
- 本轮 `:app:compileDebugKotlin` 仍在 Gradle Wrapper 下载阶段因 `mirrors.cloud.tencent.com` DNS `UnknownHostException` 失败，未进入 Android 编译；未改镜像、未生成 APK。
- 当前仅完成分页核心与基础文字绘制宿主迁移；完整 `ReaderCanvasSurface`、iOS Curl 仿真翻页、富文本图片、文本选择/批注及完整装饰 UI 尚待下一阶段接入。详见 `reports/ROUND108_LEGADO_READER_REFACTOR_20261121.md`。

## Legado 阅读器与书源重构第二阶段（Round109，2026-11-21）
- 复用 Legado 上游 `BookSource/SourceAnalyzer` 规范化入口，将旧版 `ruleSearchUrl`、`ruleSearchList`、`ruleFindUrl`、`ruleChapterList`、`ruleBookContent` 等格式映射为统一运行配置；搜索、发现、目录、章节正文与整本书读取共用同一份运行视图。
- 发现页兼容新版 JSON 数组/对象、传统多行 `分类::URL` 以及 Rhino 脚本动态返回结果；书源 `header` 脚本通过 Reader 专属 Rhino 执行。
- 规范化只生成内存运行视图，原始 JSON 和未知字段仍原样保留；继续保持书源 Rhino 与音乐 QuickJS 完全隔离。
- 增加真实 iOS Curl 模式：迁入 Legado 的 Curl 控制器、页面栈、GLES/Canvas 渲染器与几何网格核心；清风阅读页通过 `ReaderPageWindow` 和三页快照池提供前后页，完成自动折页动画后才提交当前页索引。
- 增加异常和内存回退：页面快照捕获失败或 GLES/Canvas 渲染不可用时回退到页面快照绘制；章节、字体、排版和视口变化时取消过期动画事务。
- iOS Curl 几何核心单独 Kotlin/JVM 编译通过，8 组方向/绑定组合 smoke 通过；集成静态检查 17/17，通过源格式兼容、搜索请求、Rhino 生命周期、跨阶段会话与音乐隔离回归。
- 未接入 Legado 完整 `ReaderCanvasSurface` 的富文本图片、文本选区、批注和阅读装饰系统；当前 Curl 模式使用清风已经接入的 measured-page 文字页面宿主，支持点击热区触发自动折页，尚未接入手指拖角实时卷页。
- 未新增下载直链加密或旧下载任务迁移。Android Gradle 编译因既有 Wrapper 镜像 `mirrors.cloud.tencent.com` DNS 解析失败，在下载 Gradle 9.0.0 阶段中止；未改镜像、未生成 APK、未完成真机验收。
- iOS Curl 几何包保留其 MIT 许可证；Legado 应用层复用保留 GPL-3.0 许可说明。详见 `reports/ROUND109_LEGADO_READER_AND_SOURCE_REFACTOR_20261121.md`。

## 阅读中心
- 阅读书源执行环境独立使用 Rhino；音乐音源执行继续使用 QuickJS，两套引擎、规则、网络桥和会话隔离。
- 按书源与书籍 URL 隔离阅读脚本会话，降低同一书源多本书之间的变量串用风险。
- 兼容大小写不同的 JS 规则前缀和闭合标记。
- `java.ajax` 响应增加 BOM、HTTP charset、HTML meta charset 识别，改善 GBK/GB18030 等页面编码兼容。
- 继续保留书源导入宽容策略；第三方规则兼容性需要结合实际网站逐条验证。

## 局域网文件传输
- 加固断点续传任务取消与 prepare 并发时的注册表一致性。
- 续传 checkpoint 失效时返回明确过期状态，发送端清理旧 token 并有限重启任务。
- 接收端磁盘 I/O 错误与客户端请求错误分开分类，便于重试和诊断。
- 保留 mTLS、设备证书身份与文件 SHA-256 完整性校验设计。

## 保持不变
- 音乐、阅读、视频继续保持独立 UI 与业务边界。
- 音乐取链仍使用 QuickJS；阅读书源仍使用 Rhino。
- 清风快传与云枢局域网目录共享统一入口，但保留两种不同模式：LocalSend 负责设备主动发送/接收；云枢负责本机目录常驻共享与远端原生应用内浏览/下载。
- 不修改 Gradle 镜像源，不提交本地签名密钥或 `local.properties`。

## 已知限制
- Round102 的 Gradle Wrapper 下载受项目既有镜像域名 DNS 解析失败影响，未完成 Android 全工程编译与 APK 构建。
- 尚未完成两台 Android 设备的 mTLS、断网恢复、Wi-Fi 切换和大文件哈希一致性验收。
- 尚未逐条在线实测全部导入书源；静态结构检查和 Rhino JVM 冒烟测试不能证明所有站点规则均可用。
- 版本号升级是源码版本元数据更新，不代表已经完成商店发布或签名 APK 交付。

### 2026-11-20 天气模块续作
- Open-Meteo 模式城市搜索切换到 Open-Meteo Geocoding API。
- 自定义天气 URL 强制 HTTPS。
- 自定义认证请求头仅在自定义 Provider 请求时发送，避免跨数据源泄露请求头凭据。
- Gradle 编译因镜像域名 DNS 失败而未启动；未更改镜像源。

### 2026-11-20 天气模块续作 Round3
- 天气 Provider 统一读取设置；和风、自定义、WeatherAPI.com Key 分槽并使用本机加密存储，后台刷新同步使用当前 Provider 配置。
- 接入 Visual Crossing 免 Key Timeline 实况/小时/逐日数据，增加 15 分钟内存缓存和来源署名。
- 接入 WeatherAPI.com Forecast/Search，支持实况、逐小时、3 日预报与城市搜索；Key 单独加密存储。
- 天气 API 管理页面增加多数据源卡片、API 地址、免费层边界和独立密钥输入；定位权限及系统定位关闭改为显式弹窗。
- 对未提供 AQI、官方预警、生活指数的 Provider 明确显示不支持，移除默认虚构生活建议。
- Gradle 全工程编译仍被既有镜像 DNS 问题阻断；未执行在线 API 和真机验收，详见 `reports/history/weather/WEATHER_API_ROUND3_20261120.md`。

### 2026-11-20 天气定位与授权整改 Round4
- 天气页面改为监听导航目的地 `ON_RESUME`，每次进入或从系统设置返回都重新检查应用定位权限与系统定位总开关。
- 授权成功后自动执行位置解析与天气刷新；首次定位未返回时在同一进入流程内重试，并回退到已选城市/缓存城市刷新，不再要求用户退出后第二次进入。
- 系统定位关闭时显示独立弹窗；多次拒绝应用权限后提供应用详情设置入口；拒绝权限仍可手动选城。
- GPS 与 NETWORK 定位请求改为并发等待，增加单飞刷新保护，减少生命周期回调造成的重复请求。
- 定向静态回归 13/13 通过，定位解析器使用轻量 Android 接口桩独立编译通过；完整 Android 编译仍受既有 Gradle 镜像 DNS 失败影响，未修改镜像，未完成真机验收。详见 `reports/history/weather/WEATHER_LOCATION_ROUND4_20261120.md`。


### 2026-11-20 局域网传输中心统一 Round103（历史状态，已由 Round104 修订）
- 将 `file_share` 与历史 `cloud_lan_share` 入口统一映射到同一个原生 Compose「局域网传输中心」，文件工具页与工具中心不再显示两套局域网功能入口。
- 旧云枢 HTTP 网页目录共享在用户进入统一中心时停止服务并清除持久化访问 token/地址；接收方不再被引导到浏览器目录页。
- 新中心只调用嵌入式 LocalSend Activity；系统文件选择器通过 `ACTION_SEND` / `ACTION_SEND_MULTIPLE`、`ClipData` 和只读 URI 授权将文件交给上游。文件夹选择、设备发现、接收审批、队列、重试/取消由 LocalSend 上游实现。
- 隐藏 LocalSend 发送模式中的网页链接分享入口和接收页网页上传入口，保留设备到设备应用内互传。
- 重要限制：当前工作环境未安装 Flutter/Dart/Rust，因此 Flutter AAR 未生成；新中心已移除静默回退到旧 Kotlin 传输引擎的行为，但 LocalSend Activity 仍需执行固定工具链构建、宿主编译和双设备验收后才能作为可运行功能交付。详见 `reports/ROUND103_UNIFIED_LOCALSEND_TRANSFER_CENTER_20261120.md`。

### 2026-11-20 云枢目录共享恢复 Round104
- 恢复传输中心第二模式「云枢目录共享」，与「设备互传 · LocalSend」并列显示；两种模式共用 Compose 入口，但不混用协议。
- 移除进入传输中心时停止云枢服务、清空偏好设置、释放 SAF 目录持久授权的破坏性清理逻辑。
- 云枢主机改为 TLS 双向认证 socket；配对 JSON 含 IPv4 局域网地址、临时 Bearer Token 和 SHA-256 服务器证书指纹。客户端固定证书指纹后使用本机证书完成 mTLS。
- 删除云枢服务的 HTML 目录页面；仅保留原生客户端调用的 `/api/info`、`/api/list` 和 `/download`，客户端支持目录层级浏览及通过系统保存文件选择器下载。
- 停止共享时关闭会话、清除临时 token/端口/地址/指纹，但保留已选择的 SAF 目录授权，便于再次启动；新增启动中/取消状态，避免反复触发服务启动。
- 系统保存文件前过滤远端文件名中的路径分隔符和控制字符。云枢当前仅支持 IPv4；客户端断点续传、完整文件 SHA-256 校验、桌面原生目录浏览客户端尚未实现。单目录列表上限 2,000 项、每个共享会话最多登记 12,000 个文档；服务端 Range 能力不代表已有断点恢复 UI。
- 验证：Round104 专项 27/27、云枢 31/31、统一入口 22/22、阅读与云端路由回归 32/32；Round101/102、LocalSend readiness 回归均通过。Android 全工程编译因既有 Gradle Wrapper 镜像 `mirrors.cloud.tencent.com` DNS 失败而未能启动，未更改镜像；尚未完成 APK 构建与两台真机验收。详见 `reports/ROUND104_CLOUD_SHARE_NATIVE_CLIENT_20261120.md`。

### 2026-11-20 网盘解析独立接入 Round105
- 新增独立 `pan_resolver` 页面和路由，保持 `CLOUD_DRIVE = CLOUD_LAN_SHARE` 旧兼容关系不变；网盘解析不与清风快传、云枢局域网共享共用业务状态。
- 工具中心和文件工具页新增“网盘解析”入口，支持分享链接粘贴、常见平台识别、提取码录入和交给 YunX 深链唤起。
- 本轮没有复制 AGPL-3.0 的 YunX 解析源码；平台账号、Cookie/JWT、目录浏览、取链与下载仍由独立 YunX 应用执行。工具箱本身不保存网盘凭证和分享历史。
- 对照 YunX 的 `DeepLinks` 实际接收逻辑核验 `url`/`pwd` 参数，并修正目标包名引用及识别 URL 规范化交接。定向静态检查 16/16、纯 Kotlin JVM 冒烟通过。
- 目前是单向应用间深链接入，不包含清风工具箱内的原生网盘目录视图/账号中心/下载队列接管；Android 完整编译仍受 Gradle 镜像 DNS 阻断。详见 `reports/ROUND105_PAN_RESOLVER_YUNX_INTEGRATION_20261120.md`。


### 2026-11-20 YunX 完整功能源码集成 Round106
- 基于 Round104 最新双模式局域网传输源码及用户提供的 YunX 1.3.1，上游 AGPL-3.0 代码按用户确认接入同一 APK，作为 `:feature-yunx` 独立 Android Library。完整保留上游网盘/媒体解析、账号、多账号、分享目录、直链解析、图集/媒体预览、批量下载、下载队列、分片并发、断点续传、收藏/历史、临时转存清理、认证备份恢复、代理/设置和诊断功能。
- YunX 工作台使用自己的 Activity、Room `yunx.db` 和 `yunx_settings`；网盘解析仍是独立功能区，不与清风快传 LocalSend 或云枢目录共享共用业务状态。旧 `CLOUD_DRIVE = CLOUD_LAN_SHARE` 兼容别名未改变。
- 将常见网盘/媒体账号凭证、GitHub Token、下载请求头与备用下载源改为 Android Keystore AES-256-GCM、purpose AAD；读取历史明文/v1 凭证成功后迁移，密钥失效时保留记录。下载任务主 URL/音轨 URL/动图 URL 仍保留上游数据库字段格式，可能含短时签名参数，详见 `PRIVACY.md`。
- 修复 YunX 原应用包名依赖的启动/链接组件问题；关闭上游独立 APK 更新器，关于页与引导页显示上游组件版本，Gopeed 内核预发布开关保留并只作用于内核 Release。成人/受限分级媒体作品在产生直链前拦截。
- 工具链调整为 AGP 8.13.2、Kotlin/Compose 2.4.21、KSP 2.3.12；Gradle Wrapper 镜像 URL 保持不变。版本选择核对 Kotlin 官方兼容矩阵与 KSP 要求。
- 验证：Round106 静态断言 41/41、宿主与 YunX 资源 XML 231 个解析无误、独立 Kotlin JVM 链接识别测试 13 个网盘域名用例及提取码/深链编码测试通过。Android 全工程编译仍在 Wrapper 下载阶段因 `mirrors.cloud.tencent.com` DNS 解析失败而无法启动；没有 APK、Android 编译通过或真机验收的结论。
- 许可：根目录 `LICENSE` 按 AGPL-3.0 发布，保留 YunX 源文件版权头、`licenses/YunX/LICENSE`、`COPYING.md` 与第三方声明；其他既有第三方依赖的许可仍须独立满足，AGPL 不替代它们。


### 2026-11-22 阅读器选区、批注合并与 Rhino 请求增强 Round116
- 分页阅读选区增加起止拖拽手柄，按文字测量位置回映射到章节 UTF-16 字符偏移；延续 Round115 视口级长按和边缘自动滚动/翻页。当前手柄只支持当前页可见端点，跨章节连续拖拽仍未完成。
- 批注面板增加 JSON 导入/合并入口；导入上限 8 MiB，按 ID 合并，较新更新时间胜出，删除墓碑优先，避免旧备份复活删除记录。仍为手动 JSON 同步，不是云端实时同步。
- 阅读 Rhino `java.ajax(url, options)` 扩展 GET/POST、请求头、正文和字符集；请求体 256 KiB、响应体 4 MiB 限额；逐跳读取重定向响应 Set-Cookie，按精确主机隔离 Cookie，跨主机重定向不转发显式 Cookie/Authorization。
- 阅读 Rhino 与音乐 QuickJS 保持独立；未修改音乐/视频 UI、YunX、LocalSend、云枢传输。未新增下载直链加密、未迁移旧下载记录、未改变下载 URL 字段结构；Gradle 镜像源未修改。
- **未完成项**：Legado `loginUi/loginJs` 完整登录表单与动作、持久化 CookieStore 生命周期/自动刷新 UI、跨章节双端点连续选择与批注定位、可视化规则编辑器、实际网络诊断请求链仍未完成。本轮不能宣称用户列出的全部目标已交付。
- 验证：Round116 源码契约 21/21；Round110 16/16、Round111 33/33、Round112 39/39、Round113 29/29 + EPUB 夹具 12/12、Round114 24/24、Round115 20/20、Reader Rhino 生命周期 10/10、阅读/音乐隔离 10/10；质量门禁 XML 151/151、Kotlin 453 文件扫描、路由/资源错误 0、警告 0。Round109 iOS Curl 上游对照测试因历史工作目录缺失未执行。Android 编译仍在 Gradle Wrapper 下载阶段因原镜像 DNS UnknownHostException 失败，无 APK/真机验证。


### 2026-11-29 阅读器书源 HTTP 响应兼容 Round120
- 新增独立响应解码器，统一处理书源主 HTTP 请求与 Rhino `java.ajax` 响应。
- 识别 UTF BOM、HTTP charset、书源显式响应编码、HTML meta charset 和 XML encoding，改善 GBK/GB2312 等中文站点响应乱码问题。
- 支持 gzip、zlib deflate 和 raw deflate；压缩数据与解压结果分别受大小上限保护。
- Round120 独立 Kotlin/JVM 解码用例 8/8 通过；19 个阅读器相关回归入口全部通过。Android 全工程编译仍因原 Gradle Wrapper 镜像 DNS 解析失败而未启动，未改镜像；未生成 APK、未进行真实网站连通或真机验收。详见 `reports/ROUND120_READER_SOURCE_HTTP_COMPAT_20261129.md`。

### Round123 — LocalSend 核心协议原生实现（2026-11-30）
- 清风快传统一入口直接挂载清风 Kotlin/Compose 原生设备互传界面，云枢目录共享继续作为独立模式。
- 以 Kotlin 原生服务实现 LocalSend v2.2 的设备发现、注册、文件/文件夹传输、接收审批、取消、进度及 SHA-256 校验。
- 取消 Flutter AAR / Add-to-app / Activity / MethodChannel 集成路线，不加入 Boom。
- 上游参考仅保留 `packages/core`、许可证和必要来源说明；不打包上游完整 Flutter UI、Dart/Rust FFI 桥接、CLI 或服务器程序。
- 清风快传主界面仅保留发送、接收与记录等核心入口；双设备互通仍需真机验收。

### 2026-12-09 音乐歌曲信息与歌词校准 Round222
- 播放页信息面板改为“概览 / 音质 / 来源 / 歌词”四分区，补充本地音频实测参数、音乐标签、音质回退原因、取链方式/有效期、歌词来源与匹配方式。
- 新增 `AudioTechnicalInfoReader` 读取 `MediaExtractor`、`MediaMetadataRetriever` 及 ID3v2/FLAC Vorbis Comment；只对本地 content/file URI 读取，不对在线流额外发请求。
- 歌词页新增 ±10 秒、0.2 秒步进偏移校准；迷你播放器第二行补充专辑/音源/音质。版本代码由 91 升至 92，对外版本仍为 2.3。
- 本轮按要求只改源码，未执行 Gradle 编译、未构建 APK；质量门禁仅保留既有 `Theme.ToolboxApp` 多限定符重复错误。

### 2026-12-09 本地音乐信息编辑 Round223
- 播放页歌曲信息面板新增“编辑歌曲信息”，本地曲目可编辑标题/歌手/专辑/专辑艺术家/年份/曲风/曲目编号/作曲与自定义封面。
- 新增 `MusicMetadataOverrides` 本机覆盖层，不写入音频文件；播放页、队列、本地库扫描和重启恢复应用覆盖，最多保留 200 条。
- 修复歌词匹配覆盖实际音频音源，以及本地歌曲联网补封面误写在线平台音源/音质的问题。
- 版本代码 92→93，对外版本仍为 2.3；已补做 `:app:compileDebugKotlin` 编译验证（BUILD SUCCESSFUL），顺带修复 `WidgetBackdropRenderer.kt` 3 处 `Color.transparent` 误用，并用 `:app:assembleDebug` 产出 debug 签名 APK（`com.toolbox.allinone` 2.3 / 93）。

### 2026-12-10 全局暖纸主题与品牌文案清理 Round227
- 修复 R226 两处 Compose 编译错误：`MediaPlayerScreen.kt` 补 `LocalThemeDark` 导入，`MusicDiscoverScreen.kt` 的 `MusicVoyagePlaylistShelf` 改为显式 `playlists`/`onOpen` 命名参数。
- 新增 `QfVoyageTheme.kt`：统一米纸/陶土红色板、浅深两套 ColorScheme、纸感背景与 6/10/14/18/24dp 圆角；主题入口扩为原生、液态玻璃、iOS、暖纸四套，导航胶囊、工具分类色、衬线标题同步联动。
- 清理界面竞品/工具品牌：`云析/YunX` 五套语言 92 条资源改为清风/清风网盘解析/Qingfeng；`Gopeed` 125 条资源改为增强下载引擎/内核；`Legado`、`LX`、`LocalSend`、`MeloX`、`MT管理器`、`Voyage`、`苹果CMS`、`Material You` 等改为中性描述。解析器仍识别旧输入关键字，内部包名、日志 TAG、持久化 key 与协议常量未改。
- 开源合规保留：`OpenSourceScreen` 的 Legado/LocalSend/MeloX 署名、GPL/AGPL/Apache 标识、上游 URL、`reader-core/NOTICE`、`localsend-core/NOTICE`、`licenses/MeloX-GPL-3.0.txt` 与源码版权头全部保留。
- 验证：`:app:compileDebugKotlin` BUILD SUCCESSFUL；`:app:assembleDebug` BUILD SUCCESSFUL（6m 18s，123 任务）。产出 arm64-v8a 185,832,801 B（SHA256 `9a22d209…d47519`）与 universal 226,561,639 B（SHA256 `9857b23d…3e00`）debug 签名 APK，`apksigner verify` 与 `zipalign -c -v 4` 通过；未真机验收。

### 2026-12-12 Voyage 许可源码移植 Round251（未打包）
- 按 Voyage `assets/licenses/id-photo.txt` 移植 HivisionIDPhotos 构图模型：`ImageToolbox` 增加 `faceAlign`、`FaceDetector` 人脸框估计、证件照八种像素预设，以及 1795×1205 的 6 寸排版照引擎；`ImageToolboxScreen` 增加“人脸对齐”和“6 寸排版照”开关。
- 按 `assets/licenses/online-music.txt` 内置墨澜聚合音源 2.3.0（MIT）：`app/src/main/assets/lx_sources/molan_2.3.0.js` 原样分发，`MusicSourceStore.installBundledMolan()` 解析为普通 LX 脚本，`MusicEcosystemSheet` 增加一键安装卡片；未改写脚本，也未移植其 native core。
- `LxQualityPolicy` 与 `MusicQuality` 补 `master` / `atmos` / `Hi-Res` 识别与角标。
- 许可与开源页同步：`licenses/MolanMusic/`、`assets/licenses/MOLAN_*`、`THIRD_PARTY_NOTICES.md`、`OpenSourceScreen`。
- 验证：`:app:compileDebugKotlin` BUILD SUCCESSFUL；未打包 APK、未真机验收。详见 `reports/ROUND251_VOYAGE_LICENSE_SOURCE_PORT_20261212.md`。

### 2026-12-12 音乐列表扩容与生活工具入口清理 Round252（未打包）
- 发现页热歌 20→40、新歌 12→30、歌单 12→24；热歌/新歌展示各 6→20；歌单横滑首页 6→12、频道 20→24；四个榜单频道 30→60；发现页与独立搜索页结果 40→100。
- 移除工具网格与首页“高质量工具”中的“高吸引力生活工具”入口，删除对应索引映射；`LifeToolsScreen` 标题改为“生活工具”，五个二级工具仍保留为隐藏项，可由搜索/收藏/自动化进入。
- 验证：`:app:compileDebugKotlin` BUILD SUCCESSFUL（3m27s）；未打包 APK、未真机验收。详见 `reports/ROUND252_MUSIC_LIST_AND_LIFE_LABEL_20261212.md`。

### 2026-12-12 音乐 API 平台内容隔离与列表扩容 Round253（未打包）
- 发现页热歌/新歌严格按当前 API 平台加载：QQ/酷狗/酷我走各自榜单并只回退本平台搜索；网易云走官方榜；聚合才多平台竞速；阿哔/汽水无公开搜索/榜单时返回空，不再用网易云内容冒充。
- 发现页缓存按平台隔离，切换平台清空热歌/新歌/歌单/榜单/每日推荐；从其它页面切换平台后返回，通过生命周期检测整体重载。搜索页热搜随平台重载，新增酷狗热搜词。
- 专辑/歌手/歌单目录仅网易云/聚合可用；QQ/酷狗/酷我只支持单曲搜索，阿哔/汽水仅账号歌单，界面显示能力说明。
- 发现页热歌 60、新歌 50、歌单 30、每日推荐 50，热歌/新歌展示不再截断到 20；搜索页单曲 100、目录 80；榜单频道每榜 60。
- 验证：`:app:compileDebugKotlin` BUILD SUCCESSFUL（3m11s）；未打包 APK、未真机验收。详见 `reports/ROUND253_PLATFORM_CONTENT_20261212.md`。

### 2026-12-12 Voyage 接口勘察与咪咕搜索平台 Round254（未打包）
- 反编译 Voyage 1.0.17 确认在线音乐核心为 `libvoyagemusic.so` JNI + `OnlineMusicEntitlement` 授权，公开 HTTP 无法直接复刻；许可注明 wire protocol 来自墨澜 2.3.4（MIT）。
- 新增第 8 个搜索平台“咪咕音乐”：微信小程序 `search_all.do` 搜索，20 条/页、最多 5 页/100 条，解析歌手/专辑/封面/歌词/rateFormats 音质；聚合搜索加入咪咕第 5 路。
- 平台内容隔离：单平台不再被 JS 多源结果顶掉；咪咕空结果不回落网易云；咪咕热歌/新歌/榜单/热搜均走本平台。
- 平台菜单显示能力说明（如“咪咕搜索 · 同曲播放”）；音源工作台新增“当前平台能力”卡片，按平台说明搜索/榜单/目录/取链边界。
- 咪咕取链仍受公开端点 `201007/870001` 限制，播放走同曲跨平台匹配并在播放器标注实际音源；播放信息栏加“咪咕目录 · 同曲匹配”前缀。
- 验证：`:app:compileDebugKotlin` BUILD SUCCESSFUL（2m55s）；未打包 APK、未真机验收。详见 `reports/ROUND254_VOYAGE_MIGU_PLATFORM_20261212.md`。

### 2026-12-12 四主题动效语言与关键界面动画增强 Round255（未打包）
- 新增 `QfMotionLanguage.kt`：暖纸/液态玻璃/iOS/原生四套独立动效令牌，包含时长、位移、缩放、旋转、弹簧、按压抬升、播放器封面呼吸与光晕参数；通过 `LocalThemeStyle` 自动取当前主题。
- 全局导航接入主题时长与幅度；暖纸功能页保留 430ms 入场，玻璃更短更硬，iOS 更精准，原生最克制；新增只绘制不拦截输入的 `QfRouteSignatureOverlay`（暖纸墨晕 / 玻璃扫光）。
- 工具网格、工具列表、首页工具网格接入主题化错峰入场与按压抬升；只编排首屏前 9 项，避免长列表滚动反复动画。
- 播放器封面增加主题签名：暖纸墨色呼吸、玻璃斜向扫光、iOS/原生轻呼吸；仅在播放中运行，暂停直接静止。
- Voyage 歌单货架增加卡片错峰入场；阅读中心 Tab 切换改为主题化转场；文件管理器网格/列表接入 `animateItem`，排序与刷新更稳定。
- 验证：`:app:compileDebugKotlin` BUILD SUCCESSFUL（3m17s）；未打包 APK、未真机验收。详见 `reports/ROUND255_MOTION_LANGUAGE_20261212.md`。

### 2026-12-12 主界面四主题视觉落地 Round256（未打包）
- 首页概览卡按四套主题切换：原生品牌渐变、液态玻璃半透明高光玻璃卡、iOS 浅色分组卡、暖纸米纸/陶土纸卡；分别配置边框、阴影、文字/图标前景与装饰光。
- `HeroStat` / `HeroDivider` 改为接收主题前景色，修复玻璃/iOS/暖纸主题下仍使用 `onPrimary` 的对比度问题；首页状态条、搜索框圆角随主题变化。
- 玻璃主题状态条改为 0.78 透明表面；未改工具数据、路由、收藏/最近使用或业务逻辑。
- 验证：`:app:compileDebugKotlin` BUILD SUCCESSFUL（3m9s）；未打包 APK、未真机验收。详见 `reports/ROUND256_HOME_THEME_20261212.md`。

### 2026-12-12 首页四主题版式深化 Round257（未打包）
- 新增 `HomeThemeVisual` 首页主题规范：四套主题分别定义大卡/卡片/控件/chip 圆角、表面、边框、阴影与唯一强调色角色；组件不再各自硬编码。
- `CategoryChip`、`ToolGridCard`、`RecentCard`、`QuickEntryCell`、`QualityToolCard`、`HomeDailyPulse`、`HomeSectionLabel`、首页搜索框/空状态与主界面悬浮任务条全部接入主题规范；玻璃为半透明表面+白描边+10dp 阴影，iOS 为分组卡+蓝色选中，暖纸为纸卡+陶土细线+9–16dp 圆角，原生保持品牌主色。
- iOS 选中 chip 底色压深 14%，暖纸选中文字改用 ClayDeep/ClayLight，避免白字/陶土小字低于 AA 对比度。
- 验证：`:app:compileDebugKotlin` BUILD SUCCESSFUL（3m7s）；未打包 APK、未真机验收。详见 `reports/ROUND257_HOME_THEME_DEEP_20261212.md`。

### 2026-12-12 iOS 主题导航材质 Round258（未打包）
- `LiquidCapsuleNav` 读取当前主题并新增 iOS 分支：实色分组表面、22dp 圆角、2dp 阴影、`outlineVariant` 细描边；选中指示块改为 `primaryContainer`，文字/图标用 `onPrimaryContainer`，避免玻璃高光与低对比白字。
- 暖纸纸卡+陶土块、玻璃 `glassBrush`、原生中性条保持原样；tab 数据、路由与点击逻辑未改。
- 验证：`:app:compileDebugKotlin` BUILD SUCCESSFUL（2m57s）；未打包 APK、未真机验收。详见 `reports/ROUND258_IOS_NAV_THEME_20261212.md`。

### 2026-12-12 垃圾清理信息面板补足 Round259（未打包）
- 清理页新增设备共享存储总/已用/可用容量条、最近扫描时间、扫描覆盖字节、耗时与深度扫描状态。
- Hero 增加“安全可清 / 需复核 / 已扫描”三格指标；垃圾构成补安全/风险金额拆分和类别百分比。
- 新增“重点文件”前 6 项，显示父路径、分类、修改时间、大小、风险标签与勾选，联动底栏清理金额。
- 分类明细补占可回收比例、最大单文件与修改时间；展开项补父路径/大小/日期；修复安全/风险 Tab 不过滤分类的问题。
- 新增无垃圾空状态与扫描失败重试卡。
- 验证：`:app:compileDebugKotlin` BUILD SUCCESSFUL（5m37s）；未打包 APK、未真机验收。详见 `reports/ROUND259_CLEANER_INSIGHT_20261212.md`。

### 2026-12-12 清理报告导出 Round260（未打包）
- 垃圾清理页新增顶部栏分享入口与“垃圾构成分析”卡内“报告”按钮，扫描结果为空时禁用。
- 报告包含生成时间、共享存储已用/可用/总计、扫描覆盖/项数/耗时、可回收总额与安全/复核拆分、分类占比、重点文件前 6 项及受保护目录说明。
- 报告用 Material3 对话框预览，支持复制到剪贴板和 `ACTION_SEND` 系统分享；不落临时文件、不触发重新扫描。
- 验证：`:app:compileDebugKotlin` BUILD SUCCESSFUL（5m34s）；未打包 APK、未真机分享验收。详见 `reports/ROUND260_CLEANER_REPORT_20261212.md`。

### 2026-12-12 补充 12-12 更新公告 Round261（未打包）
- `AppVersion.kt` 新增并置顶 `v2_3_experience_2026_12_12`（2026-12-12），正文覆盖首页/导航四主题、四主题动效、清理信息面板与报告、音乐平台与榜单、阅读器书源、在线影视合并、文件管理器双窗口与快传迁移。
- 同步最新公告 ID/标题/`ANNOUNCEMENT` 常量；保留 12-09 及更早全部历史公告，版本仍为 2.3 / 93。
- 验证：`:app:compileDebugKotlin` BUILD SUCCESSFUL（2m55s）；未打包 APK、未真机验证弹窗。详见 `reports/ROUND261_ANNOUNCEMENT_20261212.md`。

### 2026-12-12 全应用弹窗方框规范统一 Round262（未打包）
- 新增 `QfPopupDefaults.dialogShape/sheetShape` 与 `LocalQfPopupCorner`，由 `Theme.kt` 按用户形状偏好（rounded 34 / square 14）和主题（iOS 30 / Voyage 24 / 默认 28）统一提供，和 `MaterialTheme.shapes.extraLarge` 同源。
- 18 个 `ModalBottomSheet` 全部改为 `shape = QfPopupDefaults.sheetShape`；`MusicThemeSheet` 的硬编码 22dp、网页登录浮层 24dp、剧集详情浮层 26dp 全部改为共享 dialog shape。
- 八字排盘移除 `android.app.DatePickerDialog` / `TimePickerDialog`，改用 Material3 日期/时间弹窗并补共享 shape；倒计时、愿望胶囊、人生时间轴 3 个日期弹窗同步补 shape。
- 新增 `tools/audit_popup_shapes.py`：扫描 102 个 `AlertDialog`、18 个 `ModalBottomSheet`、4 个 `DatePickerDialog`、1 个 `TimePickerDialog`、3 个自定义 `Dialog`，全部通过。
- 修复批量插入 import 导致的 5 个 `@file:` 文件 import 位于 `package` 前、`MusicThemeSheet` 重复 `shape` 参数的编译错误。
- 验证：`python3 tools/audit_popup_shapes.py` 退出码 0；`:app:compileDebugKotlin` BUILD SUCCESSFUL（3m29s）；未打包 APK、未真机逐页验收。详见 `reports/ROUND262_POPUP_AUDIT_20261212.md`。

### 2026-12-12 主题语言 2.0：形状/材质/排版 Round263（未打包，静态验证）
- 新增 `QfShapeScale` / `LocalQfShapeScale`，`MaterialTheme.shapes`、`QfShape`、弹窗圆角共用一套主题圆角：原生 8/12/16/20/28、玻璃 10/14/20/26/32、iOS 12/14/18/22/30、暖纸 6/10/14/18/24。
- 新增 `QfCardDefaults`：原生实色+30%细描边+2dp 阴影、玻璃半透明+白高光+10dp 阴影、iOS 分组实色+发丝线+2dp 阴影、暖纸纸卡+陶土线+0dp 阴影；`QfSurface`/185 处卡片/顶栏统一接入。
- 标题排版按主题区分：玻璃 -0.15sp/Medium、iOS -0.35sp/SemiBold、暖纸衬线 +0.15sp；原生保持系统无衬线。
- `QfSectionHeader` 在 iOS 加 2dp 主色竖条、暖纸加 3dp 陶土竖条；iOS 背景改为分组灰底 + 极淡纵向渐变，原生保留品牌径向光。
- 设置页与主题工作室样式卡改用 `qfStylePreview()`，直接展示目标风格的圆角、表面、描边、阴影、强调色和字体。
- 新增 `tools/audit_theme_language.py`；按用户要求不跑 Gradle，`audit_theme_language.py` 与 `audit_popup_shapes.py` 均通过。详见 `reports/ROUND263_THEME_LANGUAGE_20261212.md`。

### 2026-12-13 Qf 组件层：按钮/筛选片主题化 Round264（未编译，静态验证）
- 新增 `ui/theme/QfButtons.kt`：`QfButton`、`QfOutlinedButton`、`QfTextButton`、`QfFilledTonalButton`、`QfFilterChip` 与 `QfButtonDefaults`，只覆盖 `shape`，颜色/高度/边框/点击逻辑原样透传。
- 主题形状：原生 12dp 小圆角、玻璃胶囊、iOS 22dp 大圆角、暖纸 6dp 锐角；TextButton 对应 12/胶囊/18/10dp。
- 通过 import alias 接入 64 个 Button、57 个 OutlinedButton、76 个 TextButton、49 个 FilterChip、7 个 FilledTonalButton 调用文件；屏幕层直接导入 Material3 上述组件为 0。
- 权限说明弹窗、空态重试、成熟度提示等 `ui/theme` 内部按钮同步改为 Qf 组件。
- 新增 `tools/audit_component_theme.py`；`audit_component_theme.py`、`audit_theme_language.py`、`audit_popup_shapes.py` 均通过；按用户要求未跑 Gradle、未打包 APK。详见 `reports/ROUND264_QF_COMPONENTS_20261213.md`。

### 2026-12-13 Google / Material 3 第五套主题 Round265（未编译，静态验证）
- 新增 `ThemeStyle.GOOGLE` 与 `buildGoogleLightScheme/buildGoogleDarkScheme`：M3 基线紫 26 个 color roles、五级 `surfaceContainer`、动态取色优先；AMOLED 只压暗背景层，保留表面层级。
- 形状阶改为 M3 标准 4/8/12/16/28dp；`QfButtonDefaults` Google 走胶囊，TextButton 8dp；`QfCardDefaults` Google 为实色表面、`outlineVariant` 30% 描边、0dp 阴影、去品牌渐变。
- 首页新增 Google 规范：Hero 用 `primaryContainer` 色调卡、28dp 圆角、2dp 阴影；工具卡/快捷入口/分类 chip 改用 `surfaceContainerHigh`；搜索框 28dp。
- 导航条改为 28dp `surfaceContainer` 胶囊，选中指示器 `secondaryContainer`；底部任务条 16dp `surfaceContainer`。
- 设置页新增全宽“Google 风格”卡与“Google Material 3”预览；主题工作室新增全宽 Google 风格选择；主题弹窗改为可滚动，避免第五张卡挤出底部按钮。
- 新增 `tools/audit_google_theme.py`，并扩展组件/主题语言审计到五套主题；四条静态审计均通过，`ThemeStyle.GOOGLE` 引用 31 处。
- 按用户要求未跑 Gradle、未打包 APK、未真机截图；动态色仅 Android 12+ 生效，关闭动态色时回落 M3 基线紫。详见 `reports/ROUND265_GOOGLE_THEME_20261213.md`。

### 2026-12-13 Compose Preview 不打包预览入口 Round265.1（未跑 Gradle）
- `app/build.gradle.kts` 增加 debug `androidx.compose.ui:ui-tooling`；`ToolboxTheme` 新增 `styleOverride: ThemeStyle?`，Preview 可固定 Google 主题而不写 SharedPreferences。
- `HomeScreen.kt`、`SettingsScreen.kt`、`ThemeStudioScreen.kt` 各新增一个 `@Preview` 组件画廊，直接复用 `HomeOverviewCard`、`QualityToolCard`、`CategoryChip`、`ThemePreviewCard`、`ThemeStyleCard`、`StudioChoice`，不是另写 HTML 假组件。
- 三个 Preview 统一 390dp 宽、浅色 Google 主题；首次 Android Studio Sync 后即可在 Preview 面板查看，不需要打包 APK 或模拟器。
- `tools/audit_google_theme.py` 增加预览入口检查；静态审计通过，`@Preview` 3 个。`:app:compileDebugKotlin` BUILD SUCCESSFUL（首次 6m39s），顺带修复 `FeatureUi.kt`/`QfProductUi.kt` 3 处 `QfFilledTonalButton` 别名调用错误；未打包 APK、未生成 PNG。
- `ui-tooling:1.11.4` 离线缓存缺失时，用系统 CA 信任库联网解析一次后恢复 `--offline` 编译。完整页面滚动/导航/Haze/点击态仍需真机验收。详见 `reports/ROUND2651_COMPOSE_PREVIEW_20261213.md`。

### 2026-12-13 Compose Preview 编译实测 Round265.2（未打包）
- `:app:compileDebugKotlin` 首次完整编译 `BUILD SUCCESSFUL in 6m39s`；修复 `FeatureUi.kt`/`QfProductUi.kt` 3 处 `QfFilledTonalButton` 别名调用后，任务检查器复跑 `BUILD SUCCESSFUL in 2m09s`（`UP-TO-DATE`）。
- `ui-tooling:1.11.4` 离线缓存缺失时，用系统 CA 信任库联网解析一次后恢复 `--offline` 编译；未修改 Gradle 仓库。
- 未打包 APK、未生成 Preview PNG、未在 Android Studio 面板实际渲染；完整页面滚动/导航/Haze/点击态仍需真机验收。详见 `reports/ROUND2652_PREVIEW_COMPILE_20261213.md`。

### 2026-12-13 Google 主题视觉修复 Round266.1（layoutlib 截图验收）
- 首页「精选」角标改为 `surfaceContainerHigh` 实底 + 3dp 表面色外圈，解决半透明角标叠在 116dp 计算器图标上、白色按键透出像被裁一半的问题。
- 液态玻璃样式卡阴影 9dp→0，内层样片统一去阴影，表面 alpha .74→.84、白边 .58→.72；不再出现灰黑重影，整卡保持浅紫。
- 主题工作室 Preview/`@PreviewTest` 高度 844dp→1120dp，第 5 张 Google 卡完整显示。
- Google 底部导航选中指示器从 52×48dp 整格改为 56×32dp M3 胶囊，只托图标；选中文字回 `onSurface`，非 Google 主题不变。
- 新增 `GoogleHomeFullPreview` 与第 4 个 `@PreviewTest`，复用真实首页组件与 `LiquidCapsuleNav`，产出完整首页截图。
- `:app:updateDebugScreenshotTest` BUILD SUCCESSFUL（4m6s），reference 下 4 张 PNG；任务检查器 `run google-visual-fixes` 通过。未打包 APK、未真机测试。详见 `reports/ROUND2661_GOOGLE_VISUAL_FIX_20261213.md`。

### 2026-12-13 iOS 分组式主题、解析页去公告、音乐排行榜重做 Round267（layoutlib 截图验收）
- iOS 色板补全 grouped 背景 `#F2F2F7`、纯白 surface、`surfaceContainer` 五级分层、iOS 系统蓝/绿/橙与 14dp 弹窗圆角；不再只是“换蓝色”。
- iOS 首页改为大标题 + 日期 + 分组统计白卡：34sp 大标题、3 列工具/收藏/最近、0.5dp hairline、0dp 阴影；工具卡去掉 116dp 巨型水印和蓝色渐变；分类 chip 改成灰色轨道 + 白色选中滑块的 iOS 分段控件；底部导航去掉 Material 选中色块，改为系统蓝图标 + 灰色未选中。
- iOS 卡片统一 12dp 圆角、0dp 阴影、0.5dp hairline；按钮从 22dp 胶囊改 14dp 圆角矩形，TextButton 8dp，弹窗 14dp。
- 网盘解析页顶栏删除公告 `BadgedBox`/`Campaign` 入口及 `unreadAnnouncementCount`/`onAnnouncements` 参数；全局公告页、启动弹窗、首页公告入口保留。
- 音乐排行榜改为一次拉 100 首、先显示 20 首、滚到底自动追加 20 首，末尾显示“已到榜尾”；新增渐变榜头、平台胶囊、四段分类条、前三领奖台、紧凑歌曲行、官方榜/歌手榜横滑目录。
- 新增 `IosHomeFullPreview`、`MusicRankingPreview` 两个 `@PreviewTest`；`:app:updateDebugScreenshotTest` BUILD SUCCESSFUL（4m17s / 4m8s），reference 下 6 张 PNG。
- 未打包 APK、未真机测试；榜单各源上限不同，网易云完整榜约 100 首，超出部分需换推荐流而非继续翻页。详见 `reports/ROUND267_IOS_MUSIC_RESOLVER_20261213.md`。

### 2026-12-13 补充 12-13 更新公告 Round267.1（未打包）
- `AppVersion.kt` 新增并置顶 `v2_3_ios_music_2026_12_13`（2026-12-13），标题“v2.3 iOS 与音乐榜更新”，正文覆盖 iOS 分组式主题、音乐排行榜分批上拉与重做、解析页去公告、6 张 Compose 截图验证。
- 同步最新公告 ID/标题/`ANNOUNCEMENT` 常量；保留 12-12 及更早全部历史公告，版本仍为 2.3 / 93。
- 验证：`:app:compileDebugKotlin` BUILD SUCCESSFUL（2m55s）；未调用远程公告管理端、未打包 APK、未真机验证弹窗。详见 `reports/ROUND2671_UPDATE_NOTICE_20261213.md`。

### 2026-12-13 音乐排行榜真分页与推荐续流 Round268（静态验收 + 编译）
- `rankingForCurrentPlatform` / `toplistAny` 增加 `offset`；网易云榜单按 offset 截取，QQ 用 `song_begin`、酷我用 `pn`、酷狗用 `page`、咪咕按页收集后截取。
- 排行榜不再一次性预取 100 首：首屏只拉 20 首，滚到底按 `nextOffset` 请求下一页，追加前按稳定 key 去重；失败保留已加载并可点按重试。
- 榜单页取空或整页重复时只加载一次推荐续流（每日推荐/热歌/新歌），排除已出现歌曲，单独渲染“继续为你推荐”，不编排名序号；推荐取完显示明确榜尾。
- 榜单/推荐 Lazy 行补稳定 key 与 contentType；刷新、切平台、切分类会重置分页、推荐和错误状态。
- 验证：`tools/audit_ranking_pagination.py` 28/28；`:app:compileDebugKotlin` BUILD SUCCESSFUL（2m11s）；`:app:updateDebugScreenshotTest` BUILD SUCCESSFUL（4m18s，截图高度 1100dp）。未打包 APK、未真机连续上拉；酷我/酷狗接口在当前网络分别返回 illegal/503，需真机/可用网络复核。详见 `reports/ROUND268_MUSIC_PAGINATION_20261213.md`。

### 2026-12-13 iOS 2.0 系统控件与深色首页 Round269（静态 + 截图验收）
- 新增 `ui/theme/QfIosControls.kt`：iOS 自绘 51×31dp 开关（27dp 圆钮、44dp 触控、iOS 绿/系统灰）、4dp 轨道 + 28dp 白色圆钮滑杆（拖动放大、可保留封面色）、14dp 白卡 + 三列年月日滚轮日期选择器；非 iOS 主题原样回退 Material3。
- app 模块 33 个文件把 `Switch` / `Slider` 导入迁到 Qf alias；`BaziScreen`、`CountdownScreen`、`LifeToolsScreen` 的 4 处日期弹窗改用 `QfDatePickerDialog`，八字出生时间仍保留 Material TimePicker。
- 新增 `IosHomeDarkPreview`、`IosControlsPreview` 与两张 `@PreviewTest` 截图：iOS 深色首页、iOS 控件画廊；`QfSurface` 背景改为 `matchParentSize()`，修复卡片在有限高度 Column 中吃掉剩余高度、日期卡被挤出屏幕的问题。
- 新增 `tools/audit_ios_controls.py`；`audit_component_theme.py` / `audit_theme_language.py` 的陈旧期望同步到当前设计。任务卡 `run` 六条命令全部通过，`:app:updateDebugScreenshotTest` BUILD SUCCESSFUL（3m28s）。
- 未打包 APK、未真机拖动验证；feature-yunx 独立主题模块未迁移；日期滚轮固定 31 行，无效日期自动回收。详见 `reports/ROUND269_IOS_CONTROLS_20261213.md`。

### 2026-12-13 主界面实用功能收口与 iOS 系统配色 Round270（静态 + 截图验收）
- iOS 首页新增 `IosSystemPalette`：计算系统蓝、文本靛、文件橙、阅读绿、媒体粉、生活/效率青、测量天蓝、设计紫、系统灰、数据薄荷、安全红、开发棕，深浅色成对；仅在首页通过 `homeToolAccent(category)` 生效，全局 `ToolAccentColor` 未动。
- iOS 工具图标改为实色系统色底 + 白色 glyph，覆盖高质量卡、最近卡、快捷入口、工具网格；精选角标与“进入 →”改用系统蓝，小字对比度更稳。
- iOS 顶栏补齐公告入口，与天气、设置并列；公告仍复用 `AnnouncementSheet`。
- iOS 搜索框改为 40dp 高、10dp 圆角、灰底 `BasicTextField`，无 Material 指示线；聚焦显示“取消”，键盘搜索进入全局搜索；移除空态 `ManageSearch` 筛选图标。
- 首页“最近使用”始终展示：有记录横向卡片，无记录显示空态卡并可去全部工具；“最近”统计改为滚到该区，不再跳全局搜索。
- “高质量工具”改为按 7 条 route 稳定选取，不再因有最近记录而消失，也不按中文名匹配；预览同步 7 项并新增“最近空态”截图。
- 新增 `tools/audit_home_ios.py` 53 项；组件/主题/弹窗/iOS 控件四条既有审计通过。`:app:compileDebugKotlin` BUILD SUCCESSFUL；`:app:updateDebugScreenshotTest` 生成完整首页、深色首页、最近空态三张 PNG。
- 未打包 APK、未真机交互验证；搜索聚焦/取消、空态点击、最近滚动仅静态 + layoutlib 截图确认。详见 `reports/ROUND270_HOME_IOS_20261213.md`。

### 2026-12-13 全 App 功能补齐（第一批）Round271（静态验收 + 编译）
- 八字新增性别选择与大运/流年：阳年男、阴年女顺排，阴年男、阳年女逆排；按出生到最近节令“三天折一年”估算起运，生成 8 步大运与每步 10 个流年（干支、十神、年龄、年份），结果卡可横向切换。
- 生活工具工作台接入 `AppContainer.lifeTools`：生成结果“存备忘”时同步写入现有 Room `LifeToolRecordEntity`，新增“本机记录”区，支持点击回填、删除、空态说明；不新增数据库。
- 设备信息补网络细项：本机 IP、DNS、上下行带宽估算、Wi-Fi SSID、RSSI/等级、2.4/5/6 GHz 频段、链接速率；未授权或系统不提供时显示回退文案，不新增权限。
- PDF 工具箱新增第 17 种操作“提取文字”：`PDFTextStripper` 按页码导出 UTF-8 TXT，每页带 `===== 第 N 页 =====` 分隔；输出类型新增 TXT，加密 PDF 沿用密码参数；扫描件无文字层时输出空文本，不做 OCR。
- 新增 `tools/audit_full_app_features.py` 42 项静态契约；组件/主题/弹窗/iOS 控件四条既有审计通过；`:app:compileDebugKotlin` BUILD SUCCESSFUL（增量 3m23s）。
- 未打包 APK、未真机安装；八字起运为近似口径，未与专业排盘逐例比对；生活记录按工具展示，未做跨工具总历史；PDF 未做 OCR。详见 `reports/ROUND271_FULL_APP_FEATURES_20261213.md`。
