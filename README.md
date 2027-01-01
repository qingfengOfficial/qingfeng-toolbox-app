# 清风工具箱 v2.6（持续增强）

清风工具箱是面向 Android 10（API 29）及以上设备的工具集合，采用 Kotlin、Jetpack Compose 与单 Activity 导航结构。当前工程包含音乐、阅读、清风影厅、视频与图片处理、文件管理、转换、文字工具、天气地图、网络诊断、闹钟、健康、小组件和局域网快传等模块。

## 下载

发行包统一发在 **qingfeng-kit**（App 内「检查更新」读的就是它）：

https://github.com/qingfengOfficial/qingfeng-kit/releases/latest

本仓库只放源码；GitHub Actions 云构建（arm64-v8a Release APK）见 [构建说明](docs/GITHUB_ACTIONS_APK_BUILD.md) 与 Actions Artifacts，正式发行包统一发在 qingfeng-kit。

音源的云端清单单独放在 **qingfeng-music-sources**（App 打开「云端音源」时实时读它，改 JSON 即生效、不用发版）：

https://github.com/qingfengOfficial/qingfeng-music-sources

## 变更日志与源码包整理

- 根目录不再散落单轮变更文件：`CHANGELOG_v2.6_R64.md`–`CHANGELOG_v2.6_R122.md` 已全部合并进 `CHANGELOG_v2.6.md` 的“逐轮变更归档”并按轮次倒序保留原文；`CHANGELOG_v2.7.md`–`CHANGELOG_v3.3.md` 已合并至 `docs/changelog/CHANGELOG_v2.7_v3.3.md`。
- v2.3/v2.5 的源码包整理与发布套件说明已合并至 `docs/archive/LEGACY_PACKAGING_v2.3_v2.5.md`；`PACKAGE_FILE_INDEX.sha256` 记录当前源码包索引。
- 训练/构建临时日志、`.gradle/`、`build/`、`.kotlin/`、`local.properties` 与签名文件不进入源码包。

## 当前版本（v2.6 / versionCode 26，R122 持续增强）

> 版本号保持 v2.6 / versionCode 26 不变；以下增强以应用内公告与报告累积交付，不再递增版本号。

- **R122 增强（内容哈希记忆化 / 列表重绘不再重复算 SHA-256）**：R120 让 `stateOf` 每次都比内容哈希，而 `stateOf` 与 `statusLabel` 会在列表每次重组时对同一条脚本各算一遍（一条 74–127KB），十几条源时每次重绘就是几 MB 的 SHA-256——本题是补掉这个掉帧隐患。做法：`MusicCloudSources` 新增 `CONTENT_SHA_MEMO_ENTRIES = 16` 与 `contentShaMemo = LruCache<String, String>(16)`，`contentSha(installed)` 先取 `installed.content`、空内容直接返回 null（`fileUri` 模式），命中 `contentShaMemo.get(content)` 直接返回，未命中才算 `sha256Hex` 并 `put`。**键用脚本文本本身，不用 `(id, length)`**：作者原地改一两个字而长度不变时 `(id, length)` 会命中旧哈希，正好把 R120 要发现的那类变更吃掉——不拿正确性换性能；String 不可变、`equals` 同实例先比引用、`hashCode` 首次算出后缓存在 String 对象里，命中 O(1)，键就是原字符串引用不复制内容。`sha256Hex` 本身不做缓存（清单/下载文本只算一次）。**行为不变**：判定逻辑（内容哈希优先、防降级）一行没动。**边界**：未运行 Gradle、未真机；版本仍 2.6 / versionCode 26，工具中心 125 项，无新增依赖 / 权限 / Service。详情见 `CHANGELOG_v2.6_R122.md`、`reports/ROUND352_R122_CONTENT_HASH_MEMO_20261227.md`。
- **R121 增强（云端音源列表按日期列出、用户自己勾选）**：进音乐页的音源提醒不再「一键获取推荐」，改为**把云端清单整份列出来**——每条带版本、收录日期、支持平台、许可，按 `added` 收录日期**倒序**（`YYYY-MM-DD` 定长，字典序即时间序；未标日期的沉到末尾并显示「未标日期」，同日条目用稳定排序保持清单原顺序），每条前面一个勾选框、**勾几个装几个**，默认只勾清单标了 `recommended` 的，改了勾选就完全按用户走（按钮文案同步「获取选中 N 个」）。**修掉一处结构缺陷**：这个弹窗此前读的是**代码内置** `FALLBACK`，往仓库加源对它完全无效；现在 `LaunchedEffect` 里真读 `MusicCloudSources.loadCatalog()`，失败才回退兜底并在弹窗里说明。清单新增 `added` / `risk` 两个字段（`risk` 用于「混淆加密不可审计」「许可未声明」这类标注，App 内红字原样显示——**自选的前提是看得见代价**）。**顺带修一个真 bug**：脚本地址含中文（如墨澜的 `墨澜音乐源v2.4.0.js`）时，`java.net.URL` 不编码、`HttpURLConnection` 会把原始 UTF-8 字节写进请求行，GitHub raw 回 **400**（实测未编码 400 / 编码后 200、126,684 B），用户只看到「服务器返回 400」极易误判成源失效；新增 `MusicSourceStore.encodeUrlForRequest()` 统一编码：纯 ASCII 原样、已存在的 `%XX` 不二次编码、只编码 path/query/fragment、按码点编码避免代理对被拆坏。**边界**：目前清单仅 3 条、均为 2026-12-26 收录，**暂时看不出日期排序的差别**（日期的作用是以后加源自动置顶 + 让你看见某条多久没更新）；未运行 Gradle、未真机；版本仍 2.6 / versionCode 26，工具中心 125 项。详情见 `CHANGELOG_v2.6_R121.md`、`reports/ROUND351_R121_CLOUD_LIST_PICK_20261227.md`。
- **R120 增强（音源更新按内容哈希判定，不再只看版本号）**：云端音源作者常原地改脚本、不升版本号，按版本号比较会永远显示「已一致」，用户拿不到新内容。改为 `stateOf` **内容哈希优先**：清单带 `sha256` 且本机能算出本地 `content` 哈希时先比哈希，相同即已一致；不同再按版本号区分 `OUTDATED`（有新版）与新增的 `CONTENT_CHANGED`（同版本内容被换）。新增 `needsUpdate(state)` 统一「更新全部」计数与按钮文案、`contentSha`/`contentVerified` 供 UI 说明「本机摘要 / 只能比版本号」。`install()` 下载前先比哈希，一致直接返回不再白下一次。**保留**：本机版本高于清单时仍阻止降级（要旧版走「回滚到兜底」）；清单无哈希 / `fileUri` 模式无文本缓存时退回版本号比较。**未运行 Gradle、未真机**；版本仍 2.6 / versionCode 26，工具中心 125 项。详情见 `CHANGELOG_v2.6_R120.md`、`reports/ROUND350_R120_CONTENT_HASH_20261227.md`。
- **R119 增强（失效后一键重学：单平台、面板触发）**：R118 撤销偏好后只会回到到达顺序，「谁的结论都没了」。本轮补重学闭环：`runMatrix` 增 `platforms` 参数（默认全平台，进度分母改 `sources.size * platforms.size`），`MusicSourcePreference` 增 `relearn_<平台>` 标记与 `pendingRelearn`/`clearRelearn`（`record` 写新结论时一并清 `relearn_`/`expired_`），面板显示「待重学：QQ · 酷狗」+「重学 QQ」按钮，点一次只测该平台（1 源 × 1 平台）。**为什么不一键全自动**：撤销发生在播放失败热路径上，在那里发搜索+取链会拖慢当前回退、也违背「请求量要有代价意识」；因此播放侧只写标记、绝不发请求，重学由面板显式触发。**边界**：一次只测「待重学」列表第一个平台；与平台矩阵同一探测与失败分类（无第二套口径）；未运行 Gradle、未真机；版本仍 2.6 / versionCode 26，工具中心 125 项。详情见 `CHANGELOG_v2.6_R119.md`、`reports/ROUND349_R119_PICK_RELEARN_20261226.md`。
- **R118 增强（首选源自愈：过期 + 连续失败撤销）**：R117 的首选源是**一次性快照**，上游改脚本或线路劣化后不会自己失效。本轮补两条自愈路径：①**过期**——`best()` 读时按 `learned_at` 判 7 天，超期即返回 null（当作没学，回到到达顺序），`rawBest()` 保留原值供面板区分「没学过 / 学过但过期」；②**连续失败撤销**——`noteFailure` 只对「该平台首选脚本」记账（`miss_<平台>_<脚本>`），满 `FAILURE_THRESHOLD=2` 次就撤销该平台偏好并写 `expired_<平台>`，`noteSuccess` 一次成功即清零（只有「连续」才作数）。`recordProbeFailure`/`recordProbeSuccess` 各接一行，撤销时额外写 `scheduler.preference/revoked` trace；面板红字「首选已失效 · QQ → 星澜聚合音源（连续 2 次失败 · 原因）· 跑一次平台矩阵可重新学习」。**边界**：撤销只改「先试谁」，候选一个都不删（坏源仍会被试到，只是不再排最前）；平台健康度与熔断冷却仍按平台记，两层互不干扰；面板失效提示在打开面板时求值，播放中撤销需下次打开才可见；未运行 Gradle、未真机；版本仍 2.6 / versionCode 26，工具中心 125 项。详情见 `CHANGELOG_v2.6_R118.md`、`reports/ROUND348_R118_PREF_SELFHEAL_20261226.md`。
- **R117 增强（每平台首选源 / 矩阵结论进调度）**：平台矩阵跑完自动记下每隔平台最快的源，面板常驻一行「首选源：QQ 墨澜聚合音源 · 网易云 无可用源」，播放取链时**同平台内优先用首选脚本**。新增 `media/MusicSourcePreference.kt`（`record`/`best`/`rankOf`/`scriptNameOf`/`summary`/`clear`，存 `pref_<平台>` 与 `learned_at`）、`SelfCheckOutcome.resolveMs`（只算 musicUrl 取链那段，避免被搜索快慢污染）、`MusicSourceSelfCheck.picks/summarizePicks`（逐平台取「声明了且取链成功、resolveMs 最小」）、`MusicSourceScheduler.plan` 排序链新增 `scriptRank` 一位 + trace 追加 `/脚本名(pref)`。**为什么需要**：调度器平台健康度按**平台**记（`"QQ · 星澜聚合音源 · JS"` 被 `platformLabel()` 解析成 `QQ`），同平台几个脚本完全等价，只能 `thenBy { it.index }`（到达顺序）——谁先回谁赢，与「谁更靠谱」无关。**排序位置**刻意放在「平台健康度 / 熔断冷却」之后：首选脚本冷却时不会被硬拉最前白烧探测；`scriptRank` 只在同平台 score 相同时生效，跨平台次序不变。**过期清理**：某平台跑出「无可用源」即删除该平台旧键。**边界**：结论来自一次矩阵（样例曲「晴天」），是「此刻这台机器上的相对快慢」而非长期质量评分；只存首选一名、不改并发上限/探测预算；未运行 Gradle、未真机点按（播放侧顺序变化需真机听感与日志双重确认）；版本仍 2.6 / versionCode 26，工具中心 125 项，无新增依赖 / 权限 / Service。详情见 `CHANGELOG_v2.6_R117.md`、`reports/ROUND347_R117_PLATFORM_PICK_20261226.md`。
- **R116 增强（平台矩阵自检 / 每源 × 每平台）**：云端音源新增「平台矩阵」——对每个已安装源的每个平台（QQ / 酷我 / 酷狗 / 网易云 / 咪咕）各真跑一次「搜索 → 取链」，逐格给结果，再按平台汇总成「QQ 2/3（星澜 1180ms、墨澜 5320ms）」。与「全部自检」分工明确：全部自检每源跑到第一个成功平台就停（回答「源能不能播」），矩阵把所有格子都试一遍（回答「QQ 几个源能用、哪个平台全挂」）。新增 `MusicSourceSelfCheck.runMatrix`（源×平台串行、`onProgress` 回报「星澜 · QQ（2/15）」）、`probePlatform`（失败原因复用全部自检的同一套分类：加密地址 / 超时 / 空 / 非可播地址）、`summarizeByPlatform`（**分母只算声明了该平台的源**，未声明的记「未声明：…」，避免把覆盖范围问题误读成故障）、`summarizeMatrix`、`PLATFORM_LABELS`/`aliasesOf`（tx/qq、kw/kuwo 归一到同一列，列顺序固定防排版跳动）；面板在同排动作里加「平台矩阵」，运行中显示逐格进度，结束后写一条矩阵日志并支持「收起矩阵」。**代价**：请求量从「源数」涨到「源数 × 5」，所以单独按钮、串行、只对已安装源，不与全部自检合并。**边界**：仍只读公网搜索与脚本自身 `musicUrl`，不注入 Cookie/会员凭据、不解密 QMCv2；矩阵只证「此刻能否取到可播地址」，不证每首歌可播；未运行 Gradle、未真机点按（360dp 下三个动作按钮是否换行待验收）；版本仍 2.6 / versionCode 26，工具中心 125 项，无新增依赖 / 权限 / Service。详情见 `CHANGELOG_v2.6_R116.md`、`reports/ROUND346_R116_PLATFORM_MATRIX_20261226.md`。
- **R115 增强（音源清单签名 / 信任根换成内置公钥 / fail closed）**：云端清单新增分离签名 `music-sources.json.sig`（ECDSA P-256 / SHA-256），应用内置公钥（指纹 `faca2206`），每次读清单都先验签——**签名有效才采用，未签名或验不过整条线路作废并回退内置兜底清单**。新增 `media/MusicCloudSignature.kt`（`Result` 四态 `SIGNED / BAD_SIGNATURE / NO_SIGNATURE / NO_KEY`、`PUBLIC_KEYS` 轮换列表、`verify(text, sigBase64)`、`keyFingerprint()`、`label()`；只用平台自带 `Signature.getInstance("SHA256withECDSA")` + `KeyFactory.getInstance("EC")`，不引入 BouncyCastle），`MusicCloudSources.readCatalog` 每条线路取同名 `.sig`（`signedUrl` 把后缀插在查询串之前，否则 `?nocache=…` 之后拼 `.sig` 会 404），`MusicCloudCatalog` 增 `signature`/`signatureNote`，`catalogLine` 输出签名结论；面板在回退兜底时单独一行红字说明「清单签名未通过 + 逐线路原因」。**为什么必须**：R111 的 `sha256` 只保证「清单↔脚本」一致，能改清单仓库的人可以把任意脚本写成「校验通过」，等于自证；签名后链路是「内置公钥 → 清单 → 脚本 sha256 → 脚本」。**实测**：`openssl dgst -sha256 -sign/-verify` 本地 Verified OK（96 字符 base64 / DER 71 字节）；签名已上传仓库（commit `da240c166b`），raw 与 jsDelivr 两条线上「清单 + 签名」回读均**验签通过**、清单与本地字节一致；篡改 `updated` 一个字节即被拒。维护端一键 `bash deploy/sign_catalog.sh --publish`（内含 BOM/CRLF 自检、App 内置公钥指纹比对、线上回读验签）。**边界**：Kotlin 侧 `Signature` 调用未编译未执行（本机只有 JRE 无 JDK），等价性由「同一 DER 签名的 Python/openssl 验签 + 标准 JCA 用法」支撑，属静态核对；fail closed 意味着**改完清单忘记重签= 线上直接回退兜底清单**（已在仓库 README 与脚本输出双处写明）；未运行 Gradle、未真机点按；版本仍 2.6 / versionCode 26，工具中心 125 项，无新增依赖 / 权限 / Service。详情见 `CHANGELOG_v2.6_R115.md`、`reports/ROUND345_R115_CATALOG_SIGNATURE_20261226.md`。
- **R114 增强（音源管理闭环 / 清单强制刷新 / 防降级与回滚）**：「刷新」改为强制刷新——清掉 `GithubAccel` 的 10 分钟探活缓存、先 GET 一次 `purge.jsdelivr.net` 让 jsDelivr 清缓存再把 jsDelivr 提到最前、raw 地址追加秒级 `nocache` 参数；面板新增一行「清单：命中线路 · 清单 updated · 本地读取时刻」，用于区分「拿的是旧缓存」与「真的没新内容」。卡片动作补齐 `获取 / 更新到 vX / 重新获取 / 自检 / 设为主源 / 回滚到兜底 / 删除`，按钮改到底部横排（避免四五个动作挤压状态文字）；新增「更新全部 N」串行批量更新并逐条报成败；新增防降级（本机版本高于清单记 `LOCAL_NEWER`，`install` 前置拒绝并提示「已阻止降级」，要旧版走 `rollbackToFallback` 显式回滚到内置兜底条目，仍做 sha256 校验）与 `removeInstalled`（只删本机脚本、不改云端清单）。**实测取舍**：GitHub Contents API 被本项目 `Accept` 头判 415、未认证限额 60 次/小时按 IP 计会整天 403，故不采用；jsDelivr purge 实测 200（status=finished，1.6s）后取到 2436 B / `496e8ddf…`。**边界**：raw 的 `nocache` 与 purge 属缓解手段，今日无旧缓存可复现，未证明对 raw 一定生效；未运行 Gradle、未真机点按；版本仍 2.6 / versionCode 26，工具中心 125 项。详情见 `CHANGELOG_v2.6_R114.md`、`reports/ROUND344_R114_CLOUD_MANAGE_20261226.md`。
- **R113 增强（全部自检 / 批量取链 / 一句汇总）**：「云端音源」标题栏在有已安装源时新增「全部自检」，串行对每个已安装源跑一次真实取链，结束后给一句「3 个源：2 通过（星澜 QQ 1180ms、墨澜 QQ 5320ms）；1 未通过（…）」；每源结果即时落 `qf_self_check` 与 LX 诊断日志，中途退出不丢。新增 `MusicSourceSelfCheck.summarize(...)`；串行（不并发）避免上游限流与耗时互扰，只跑已安装源、不触发下载。**边界**：结论限定「能否取到可播地址」；未做按平台汇总（请求量翻数倍）；未运行 Gradle、未真机点按；版本仍 2.6 / versionCode 26，工具中心 125 项。详情见 `CHANGELOG_v2.6_R113.md`、`reports/ROUND343_R113_SELFCHECK_ALL_20261226.md`。
- **R112 增强（音源自检 / 真取链验证 / 失败原因分类）**：云端音源卡片新增「自检」，真跑一遍「脚本握手 → 平台搜索『晴天』→ 调 musicUrl 取链」，几秒给出能不能播；失败按 `脚本未声明 musicUrl / 搜不到样例曲 / 10s 无响应 / 返回空 / 不是可播地址 / 加密地址（QMCv2）` 分类。新增 `media/MusicSourceSelfCheck.kt`（`SelfCheckOutcome`、`run/runAll/record/lastLine/log`，平台顺序 tx→kw→kg→wy→mg，音质 128k，样例曲取真实歌曲 id 而非硬编码），`LxJsEngine` 新增 `lastOutcomes` 与 `lastActionOutcome(...)`，`MusicEcosystemSheet` 加「自检」按钮与「上次自检」摘要（`qf_self_check` 持久化 + LX 诊断日志）。**边界**：只验证「源能否取到可播地址」，不代表每平台每首歌可播；只读公网搜索，不注入 Cookie/会员凭据；未运行 Gradle、未真机点按；版本仍 2.6 / versionCode 26，工具中心 125 项。详情见 `CHANGELOG_v2.6_R112.md`、`reports/ROUND342_R112_MUSIC_SELFCHECK_20261226.md`。
- **R111 增强（音源清单独立仓库 / 脚本 sha256 校验 / 加密源识别）**：清单落到独立 public 仓库 `qingfeng-music-sources`（只放 `music-sources.json` 与说明，不托管脚本），`CATALOG_URLS` = 新仓库 raw → 新仓库 jsDelivr → 旧 `qingfeng-kit` 路径 → 代码内兜底，主地址读取前先过 `GithubAccel.orderedUrls`。清单新增 `sha256` 字段：`MusicCloudSource.sha256`、`parseCatalog` 读取、`install()` 在格式校验前先比对（不符记「内容校验失败（上游可能已改动）」并换线路），`FALLBACK` 三条内置哈希，卡片 meta 显示「校验 xxxxxxxx / 未声明校验值」。`LxJsEngine` 桥接原先只认字符串，QMCv2 系源返回 `{url, ekey, qmc2_ekey}` 会被丢成 `invalid_result`；现在 JS 侧打包 `{url, encrypted}`，原生 `normalizeUrlResult`/`isEncryptedUrlResult` 明确判为 `encrypted_unsupported`——不解密、不破解，只把原因说清。**实测**：仓库清单 2436 B（含 3 条 sha256）经 jsDelivr（purge 后）与 gh-proxy.com / gh-proxy.org / ghproxy.net 均取到一致字节；三份脚本字节哈希与清单完全一致。**边界**：raw 边缘缓存改完数分钟内仍是旧版、jsDelivr `@main` 最长 12 小时（可用 purge 立即刷新）；清单无签名，哈希只保证「清单↔脚本」一致；未运行 Gradle、未真机验证；版本仍 2.6 / versionCode 26，工具中心 125 项。详情见 `CHANGELOG_v2.6_R111.md`、`reports/ROUND341_R111_SOURCE_INTEGRITY_20261226.md`。
- **R110 增强（GitHub 加速下载独立成功能 / 探活最快线路 / 本地更新包优先）**：新增 `update/GithubAccel.kt` 作为可复用的加速下载层——候选线路（`Updater.ACCEL_MIRRORS` 6 条前缀 + 官方直连，非 GitHub 地址不加前缀）、并发探活（每条 Range 1KB，429/403/空响应判不可用）、按首包耗时升序排序、结果缓存 10 分钟；`Updater.downloadSources` 改为委托该层，新增 `orderedDownloadSources`，`fetchLatest` 复用已缓存的探活顺序请求 Release API（不为 API 主动探活，避免 60 次/小时限额），`UpdateDownloader.download` 下载前先探活并显示所用线路耗时；`MusicCloudSources` 也改用该层（云端音源与软件更新共用一张线路表）。新增 `update/LocalUpdate.kt`（扫描应用更新缓存 + 外部 `files/qingfeng-updates` + 手选 APK，按同包名/同签名/versionCode 分类为新版/同版/旧版/非本应用）与 `update/LocalUpdateDialog.kt`（列表、选择文件、安装，安装走系统包安装器），设置页新增「本地更新包」入口并把「检查更新」标注为网站·附属渠道，关于页更新通道文案同步。**实测**：同等逻辑的 Python 探针（`probe_accel.py`）并发探测 7 条线路，官方直连 640ms 最快、gh-proxy.com 867ms、ghproxy.net 1456ms、gh-proxy.org 1703ms、tvv.tw 1811ms、gh.monlor.com 2395ms、ghfile.geekertao.top 429，证明固定顺序会挑到更慢线路。**边界**：探活与安装只能在真机验收；未新增依赖/权限/Service/工具（125 项），2.6 / versionCode 26；未运行 Gradle 编译与打包。详情见 `CHANGELOG_v2.6_R110.md`、`reports/ROUND340_R110_ACCEL_LOCAL_UPDATE_20261226.md`。
- **R109 增强（音源改为云端获取 / GitHub 加速 / 进音乐提醒）**：按「不要本地化」的要求，音源脚本不再随包内置。新增 `media/MusicCloudSources.kt`（`MusicCloudSource` 元信息、`MusicCloudState` 未安装/已安装/可更新、`MusicCloudCatalog` 清单与来源标记、`MusicCloudSources.loadCatalog`/`parseCatalog`/`candidateUrls`/`install`/`installRecommended`/`statusLabel`、`MusicSourcePromptPrefs` 3 天冷却），`MusicSourceStore` 用通用 `installRemoteScript(...)` 取代 `installBundledScript`/`installBundledMolan`（固定 id 覆盖更新 + 设为主源 + `LxRuntime.closeEngine` 使旧脚本缓存失效），新增 `media/MusicSourcePrompt.kt` 进音乐页提醒弹窗，`MusicHomeScreen` 在「无已启用音源且不在冷却期」时弹出；`MusicEcosystemSheet` 的「内置音源」分区改为「云端音源」（打开即读清单、逐条显示平台/许可/作者/状态、一键获取与设为主源）。下载复用 `Updater.ACCEL_MIRRORS` 的 gh-proxy 前缀线路逐条尝试并回退官方直连，清单与脚本另有 jsDelivr 镜像。**清理**：删除 `assets/lx_sources/{stellarwave_4.0.2,molan_2.4.0,molan_2.3.0}.js`（约 290 KB）与 `media/MusicBundledSource.kt`，R108 的「随包分发」表述在公告、开源致谢与 NOTICE 中同步改写。**清单已上线**：`qingfeng-music-sources` 仓库的 `music-sources.json` 实取 200，raw 579 ms / jsDelivr 1205 ms，2123 B，SHA-256 前 16 位 `8f9c4daf7f349788`，与 `deploy/music-sources.json` 字节一致；代码内仍保留兜底清单。**边界**：Node 沙箱 + 真实网络实测今日仅 QQ 可取链，酷狗/网易云三脚本全失败，不承诺可用；墨澜 2.4.1 上游未发布，只能本地导入；不注入任何平台 Cookie/会员凭据；未新增依赖 / 权限 / Service，工具中心仍 125 项，版本号仍为 2.6 / versionCode 26；按约束未编译 / 未打包，静态核对不能替代编译与真机验收。详情见 `CHANGELOG_v2.6_R109.md`、`reports/ROUND339_R109_CLOUD_SOURCES_20261226.md`。

- **R107 增强（参考版 1.1.5 音乐搜索增强 / 资料库中与全部平台）**：参考 1.1.5 `music_search_*`（11 条中文文案）语义，新增 `media/MusicSearchText.kt`（11 条文案）、`media/MusicSearch.kt`（`MusicSearchLocalHit` 与 `MusicSearchRules`：本机曲库分词匹配与标题优先排序、历史/热搜相关词整理、非聚合平台提示判断），并升级 `media/MusicSearchScreen.kt`：搜索结果新增「资料库中」本机曲库命中（最多 6 首，点按进入播放页）、平台栏新增「全部平台」快捷筛选、结果为空时展示「未找到相关歌曲」与平台说明及一键聚合重试、新增「相关搜索」词片与搜索框提示/收起/清除等文案。**边界**：在线搜索仍复用既有 `MusicApiClient` 链路，本机曲库扫描只读 MediaStore；不新增工具（仍 125 项）、依赖、权限、Service、资产；未复制 APK 代码/资源，未接参考在线接口；按约束未编译 / 未打包，静态核对不能替代编译与真机验收。详情见 `CHANGELOG_v2.6_R107.md`、`reports/ROUND337_R107_REFERENCE_MUSIC_SEARCH_20261226.md`。

- **R106 增强（参考版 1.1.5 听歌画像 / 活跃天数与完播率）**：参考 1.1.5 `music_profile_*`（25 条中文文案）语义，新增 `media/MusicProfileText.kt`（25 条文案）、`media/MusicProfile.kt`（`MusicProfileRules` 聚合活跃天数、最长连续天数、播放次数、听歌分钟、完播率、跳过率、收听最多时段、音源分布、星期分布与 Top 歌手/歌曲）、`media/MusicProfileScreen.kt`（画像指标网格与榜单、二次确认清除听歌数据）；新增 `QfRoutes.MUSIC_PROFILE`/`MainScreen` 路由与 `MusicMineScreen` 入口；`PreviewUsageDao`/`PreviewUsageRepository`/`PreviewUsageGateway` 新增 `clearMediaSessions`。**边界**：清除仅影响本机播放会话、最近播放、不感兴趣记录并重置每日推荐与喜欢的歌手/语种；无登录/云同步，未上报；不新增工具（仍 125 项）、依赖、权限、Service、资产；未复制 APK 代码/资源，未接参考在线接口；按约束未编译 / 未打包，静态核对不能替代编译与真机验收。详情见 `CHANGELOG_v2.6_R106.md`、`reports/ROUND336_R106_REFERENCE_MUSIC_PROFILE_20261225.md`。

- **R105 增强（参考版 1.1.5 不感兴趣原因与反馈管理）**：参考 1.1.5 `music_dislike_*`（9 条）+ `music_feedback_*`（9 条）语义，新增 `media/MusicDislikeText.kt`、`media/MusicFeedbackText.kt`、`media/MusicFeedback.kt`（`MusicDislikeRules` 原因选项与 7/30/90 天有效期、`MusicFeedbackStore` 本机 `qf_music_feedback` 持久化、`MusicFeedbackController` 同步每日推荐屏蔽集合/喜欢的歌手/撤销/到期恢复）与 `media/MusicFeedbackSheet.kt`（原因确认对话框 + 歌曲/歌手反馈列表与撤销）；`MusicDailyScreen` 的歌曲/歌手「不感兴趣」改为先选原因，新增反馈入口与「暂不推荐」计数，清除学习记录同时清空反馈；`MusicMineScreen` 新增「不感兴趣的内容」入口。**边界**：风格不推荐沿用既有即时切换；反馈仅存本机、不联网上报；不新增工具（仍 125 项）、依赖、权限、Service、资产；按约束未编译 / 未打包。详情见 `CHANGELOG_v2.6_R105.md`、`reports/ROUND335_R105_REFERENCE_MUSIC_FEEDBACK_20261225.md`。

- **R104 增强（参考版 1.1.5 推荐偏好与首次引导）**：参考 1.1.5 `music_taste_*`（9 条）+ `music_onboarding_*`（8 条）语义，新增 `media/MusicTasteText.kt`、`media/MusicOnboardingText.kt`、`media/MusicTaste.kt`（偏好模型、候选歌手汇总、合并每日偏好、`qf_music_taste` 持久化）、`media/MusicTasteSheet.kt`（首次引导与偏好设置）；`MusicDailyPicks.kt` 增加 `DAILY_LANGUAGES`、`likedArtists`/`likedLanguages`、关键词语种估算与推荐加权，`MusicDailyStore.save` 改为 `commit()`；`MusicDailyScreen` 首次进入自动弹出引导、新增偏好设置入口并在清除学习时保留偏好，`MusicMineScreen` 新增「推荐偏好」入口。**边界**：语种仅按标题/歌手/专辑关键词估算，不做音频声学识别；偏好仅存本机；不新增工具（仍 125 项）、依赖、权限、Service、资产；按约束未编译 / 未打包。详情见 `CHANGELOG_v2.6_R104.md`、`reports/ROUND334_R104_REFERENCE_MUSIC_TASTE_20261225.md`。

- **R103 增强（参考版 1.1.5 歌词样式）**：参考 1.1.5 `music_lyrics_*`（69 条，含无下划线标题 `music_lyrics`）语义，新增 `media/MusicLyricsText.kt`、`media/MusicLyrics.kt`（样式模型/规则/`qf_music_lyrics_style` 持久化/自定义字体 `lyrics-fonts` 私有目录导入与校验）、`media/MusicLyricsSheet.kt`（字号、字重、行高、字距、当前行位置、颜色与发光、景深模糊、边缘淡出、翻译/音译/和声字号、滚动时长、简洁歌词页、跨平台逐字歌词开关）；`MediaPlayerScreen` 的 `LyricsPage`/`KaraokeWipeText` 接入上述样式并新增复制、导出、导入、自定义字体导入/删除与偏移入口。**边界**：和声字号仅保存/回显；跨平台逐字歌词开关禁用且不请求其他平台；滚动时长用于当前行淡入/缩放与 0 值定位选择；不新增存储权限/依赖/Service/资产；按约束未编译 / 未打包。详情见 `CHANGELOG_v2.6_R103.md`、`reports/ROUND333_R103_REFERENCE_MUSIC_LYRICS_20261225.md`。

- **R102 增强（参考版 1.1.5 平台账号工具 / 核实登录与 Cookie 导入）**：参考 1.1.5 `music_account_*`（81 条中文文案）语义，新增 `media/MusicAccountText.kt`（81 条文案）、`media/MusicAccount.kt`（`MusicAccountRules` 错误映射、登录方式可用性、平台主机与登录标记校验、Cookie 请求头/cookies.txt/JSON 解析与脱敏、核实状态；`MusicAccountStore` 本机 `qf_music_account` 持久化；`MusicAccountController` 核实登录真实调用 `forceRefreshProfile`、导入 Cookie 复用 `saveCookies` 加密保存、退出复用仓库）与 `media/MusicAccountSheet.kt`（各平台状态与核实、首选登录方式、Cookie 导入、退出确认）；`MusicAccountCenterSheet` 新增入口。**边界**：扫码/短信验证未接入，面板仅提供网页登录说明与 Cookie 导入；「全部导入」仅保留文案/模型；不新增工具（仍 125 项）、依赖、权限、Service、资产；未复制 APK 代码/资源，未接参考在线接口；按约束未编译 / 未打包，静态核对不能替代编译与真机验收。详情见 `CHANGELOG_v2.6_R102.md`、`reports/ROUND332_R102_REFERENCE_MUSIC_ACCOUNT_20261225.md`。

- **R101 增强（参考版 1.1.5 自定义音源检测 / 优选模式与运行日志）**：参考 1.1.5 `music_lx_*`（107 条中文文案，其中加密格式文案按源码品牌禁用去品牌，为非逐字唯一例外）语义，新增 `media/MusicLxText.kt`、`media/MusicLx.kt`（`MusicLxRules` 优选池/指纹过期/握手角标/加密后缀识别/日志脱敏与环形追加、`MusicLxStore` 本机 `qf_music_lx` 持久化、`MusicLxController` 调用既有 `LxRuntime.inspectCompatibility` 握手并写日志）与 `media/MusicLxSheet.kt`（模式、脚本启用/主源/参与优选、检测矩阵与耗时详情、健康统计、日志筛选/清空）；`MusicEcosystemSheet` 新增「音质检测 · 运行日志」入口。**边界**：不做脚本导入/删除/更新；检测不搜索/不取链/不发外部请求，各平台音质格保持「待测」而不伪造通过；未做真实取链测速；不新增工具（仍 125 项）、依赖、权限、Service、资产；按约束未编译 / 未打包。详情见 `CHANGELOG_v2.6_R101.md`、`reports/ROUND331_R101_REFERENCE_MUSIC_LX_20261225.md`。

- **R100 增强（参考版 1.1.5 音效增强 / 十段均衡预设与压限配置）**：参考 1.1.5 `music_sound_*`（94 条中文文案）语义，新增 `media/MusicSoundText.kt`、`media/MusicSound.kt`（10 个十段 EQ 预设、3 设备适配、5 动态模式、压缩/限幅参数与估算、`qf_music_sound` 持久化、与 `MusicEqualizerPreferences` 双向映射；`MusicSoundController` 将预设写入现有系统均衡器并 `reapply`）、`media/MusicSoundSheet.kt`（总开关、预设、设备、动态模式、压缩/限幅、3D 环绕、估算电平、重置确认）；`MusicEqualizerSheet` 顶部新增「音效增强」入口。**边界**：真实 DSP 仅有系统十段 Equalizer，压缩器/限幅器/3D 环绕/设备适配只保存配置与回显并标注「部分效果暂不支持」；峰值/电平为估算；不新增工具（仍 125 项）、依赖、权限、Service、资产；按约束未编译 / 未打包。详情见 `CHANGELOG_v2.6_R100.md`、`reports/ROUND330_R100_REFERENCE_MUSIC_SOUND_20261225.md`。

- **R99 增强（参考版 1.1.5 本机音乐库 / 扫描设置与筛选）**：参考 1.1.5 `music_local_*`（112 条中文文案）语义，新增 `media/MusicLocalText.kt`、`media/MusicLocal.kt`（时长/格式/无损/标签可写、文件夹隐藏、过滤排序、完整度与补全规则）、`media/MusicLocalStore.kt`（本机 `qf_music_local` 持久化）、`media/MusicLocalSheet.kt`（扫描开关、最短时长、隐藏文件夹、补全统计与隐私说明）；`MusicLibraryScreen` 顶栏新增本地音乐设置入口，扫描记录时间/数量并按最短时长与隐藏文件夹过滤。**边界**：未实现 SAF 文件夹/文件选择器、写标签/封面、在线补全调度与自动扫描监听；相关规则文案已备；不新增工具（仍 125 项）、依赖、权限、Service、资产；按约束未编译 / 未打包。详情见 `CHANGELOG_v2.6_R99.md`、`reports/ROUND329_R99_REFERENCE_MUSIC_LOCAL_20261225.md`。

- **R98 增强（参考版 1.1.5 状态栏歌词 / 常驻通知歌词与 SuperLyric 探测）**：参考 1.1.5 `music_status_*`（25 条中文文案）语义，新增 `media/MusicStatus.kt`（25 条文案、7 类播放错误映射、`MusicStatusSettings` 与规则：健康文案、隐藏制作信息、逐字前缀、歌词行选取、通知正文/标题、偏移范围）、`media/MusicStatusStore.kt`（`qf_music_status` 本机持久化）、`media/MusicStatusController.kt`（`MusicStatusLyricRuntime` 歌词缓存与按歌曲 ID 取歌词；`MusicStatusNotifier` 独立常驻通知 `music_status_lyric` / ID 1002，播放仓库每 500ms tick 刷新且签名不变跳过；`probeSuperLyric` 用 `ServiceManager` 反射只读探测 `super_lyric.v4` / 旧 `super_lyric`）与 `media/MusicStatusSheet.kt`（SuperLyric 状态卡与重新检测、7 个内容开关、偏移步进、恢复默认确认、正在显示标记）；接线 `MediaPlaybackRepository`（状态栏通知刷新 + 切歌加载歌词）、`MediaPlayerScreen`（歌词页同步歌词）、`MusicMineScreen`（「状态栏歌词」入口）。**边界**：不新增依赖 / 权限 / Service / 资产，不引入 SuperLyricApi/AIDL，仅探测服务不向第三方发布歌词；「状态栏偏移」只保存回显，系统通知无法调整垂直位置；「投放时显示」只保存，当前无投放状态检测；7 条播放错误文案统一映射，不改既有错误链路；「逐字歌词」按逐字时间取已唱前缀，无逐字时间回退整行；未新增工具（工具中心仍 125 项）；按约束本轮未编译 / 未打包，静态核对不能替代编译与真机验收。详情见 `CHANGELOG_v2.6_R98.md`、`reports/ROUND328_R98_REFERENCE_MUSIC_STATUS_20261225.md`。

- **R97 增强（参考版 1.1.5 后台播放 / 通知、电池优化与自启动状态检查）**：参考 1.1.5 `music_background_*`（20 条中文文案）语义，新增 `media/MusicBackground.kt`（20 条文案、`MusicBackgroundState`、`MusicBackgroundRules` 的健康判定 / 状态标签 / 通知与电池优化标签 / 通道关闭提示 / 所需设置摘要）、`media/MusicBackgroundController.kt`（用 `NotificationManager.areNotificationsEnabled()`、`getNotificationChannel("media_playback")`、`PowerManager.isIgnoringBatteryOptimizations`、`ActivityManager.isBackgroundRestricted` 读取真实状态；跳转应用详情、应用通知设置、通知通道设置、忽略电池优化设置页）与 `media/MusicBackgroundSheet.kt`（状态卡、所需设置、逐项设置入口与刷新）；`MusicMineScreen`「你的音乐」新增「后台播放」入口；`MusicPlaybackService.CHANNEL_ID` 改为公开常量供查询复用。**边界**：不新增依赖 / 权限 / Service / 资产，不调用 `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` 弹窗；自启动无统一系统入口，当前跳转应用详情页由用户在厂商设置中手动开启；系统未允许前台服务时仅展示说明文案，不改变现有前台服务逻辑；未新增工具（工具中心仍 125 项）；按约束本轮未编译 / 未打包，静态核对不能替代编译与真机验收。详情见 `CHANGELOG_v2.6_R97.md`、`reports/ROUND327_R97_REFERENCE_MUSIC_BACKGROUND_20261225.md`。

- **R96 增强（参考版 1.1.5 导入歌单 / 分享链接识别与跨平台导入）**：参考 1.1.5 `music_import_*`（16 条中文文案）语义，新增 `media/MusicImport.kt`（16 条文案、6 平台枚举、分享文本 URL 提取、自动识别/手动平台、链接与歌单编号解析、酷狗未识别链接专用提示、进度文案）、`media/MusicImportRepository.kt`（`MusicImportStore` 以本机 `qf_music_imports` 保存最多 30 个歌单/每个 500 首；网易云走 `MusicApiClient.playlistDetailPageAny` 公开歌单接口，其它平台复用 `MusicAccountRepository` 登录态与桥接曲目读取；`resolvePlayable` 优先账号原生 ID，否则按歌名+歌手搜索做归一化匹配）与 `media/MusicImportSheet.kt`（平台筛选、粘贴、识别、进度与 4 类错误文案、导入/更新、打开歌单并点曲目播放、导入其他歌单、删除）；接线 `PlaylistScreen`（我的歌单操作栏「导入歌单」）与 `MusicMineScreen`（你的音乐入口）。**明确限制**：网易云公开歌单无需登录，其余平台必须先在「平台账号与歌单」登录并按平台要求配置可信账号桥接，未登录/未公开统一提示「歌单不存在或未公开」；短链（163cn.tv、c6.y.qq.com 等）与本轮未覆盖的链接形态不做网络跳转解析，提示「未能识别该链接」，酷狗不支持的分享链接提示「暂不支持此类溪语歌单链接，请使用歌单编号」、请改用歌单编号；网易云单次取歌单前 200 首（其它平台读取桥接返回曲目，存储统一上限 500 首）；导入歌单保存在独立本机列表，不写入本地歌单 URI 列表；打开歌单后按单曲点击播放，不做整单队列预取；不复制 APK 内代码或资源；未新增工具（工具中心仍 125 项）、未新增依赖/权限/Service/资产；按约束本轮未编译 / 未打包，静态核对不能替代编译与真机验收。详情见 `CHANGELOG_v2.6_R96.md`、`reports/ROUND326_R96_REFERENCE_MUSIC_IMPORT_20261225.md`。

- **R95 增强（参考版 1.1.5 收听提醒 / 歌单定时与重复提醒）**：参考 1.1.5 `music_reminder_*`（18 条中文文案）语义，新增 `media/MusicReminder.kt`（18 条文案、`MusicReminder` 与规则：仅一次/每天/工作日/周末重复、日期与时间、提前 0/5/15/30 分钟、下一次触发时间与过期判定、预览/下次/重复/通知文案）、`media/MusicReminderStore.kt`（本机 `qf_music_reminders` JSON 持久化、AlarmManager 精确/回退调度、开机/应用更新/精确闹钟权限变化重排与 `MusicReminderReceiver` 通知触发）、`media/MusicReminderSheet.kt`（歌单详情「收听提醒」面板：日期/时间选择、重复与提前通知、实时预览、保存/取消；「我的」页收听提醒总览：下次提醒、打开歌单、取消）；接线 `PlaylistScreen`（歌单详情按钮与下次提醒）、`MusicMineScreen`（你的音乐入口）、`BootReceiver`（重排）与 Manifest（新增 exported=false 的 `MusicReminderReceiver`）。**明确限制**：纯本机提醒与调度、不联网；不复制 APK 内代码或资源；复用既有 `SCHEDULE_EXACT_ALARM` / `POST_NOTIFICATIONS` / `RECEIVE_BOOT_COMPLETED` 权限（不新增权限），无精确闹钟权限时回退系统 idle 调度，实际触发时间可能被系统延后；通知复用既有「工具状态」渠道并跳转音乐库，只提醒不自动播放；仅支持歌单维度提醒；同一歌单仅保留一个提醒；按约束本轮未编译 / 未打包，静态核对不能替代编译与真机验收。详情见 `CHANGELOG_v2.6_R95.md`、`reports/ROUND325_R95_REFERENCE_MUSIC_REMINDER_20261225.md`。

- **R94 增强（参考版 1.1.5 播放方式 / 打断与恢复）**：参考 1.1.5 `music_focus_*`（27 条中文文案）语义，新增 `media/MusicFocus.kt`（27 条文案、`MusicFocusConfig` 与规则：混音/降低其他应用音量组合出的 4 种播放方式与摘要、暂停/降低音量/照常播放三种打断响应、5–80% 降低后的音量、1–30 分钟等待时限、通话始终暂停、耳机断开暂停、其他应用停止恢复判定与运行时快照）、`media/MusicFocusController.kt`（Media3 关闭内置焦点处理，改由 `AudioFocusRequest` 统一申请/释放：独占 `AUDIOFOCUS_GAIN`、降低其他应用 `AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK`、混音不申请焦点；处理 LOSS / LOSS_TRANSIENT / LOSS_TRANSIENT_CAN_DUCK 的暂停/降低/照常播放，`AudioManager.mode` 为来电/通话/响铃时始终暂停；支持打断结束继续与其他应用停止后轮询 `isMusicActive` 恢复）与 `media/MusicFocusSheet.kt`（「我的 → 偏好与维护 → 播放方式」：播放方式开关、四档降低音量 10/20/30/50%、三项打断响应、降低后的音量、通话时暂停（始终开启）、打断结束后继续、其他应用停止后继续与等待时限 1/3/5/10 分钟、耳机断开时暂停；配置存本机 `qf_music_focus`，每次改动立即保存并应用）；`MediaPlaybackRepository` 接入播放/暂停/停止/队列播完、网络恢复与 `onAudioBecomingNoisy()`，`MusicPlaybackService` 耳机断开改由播放仓库按设置决定。**明确限制**：纯本机设置与控制、不联网；不复制 APK 内代码或资源；默认值保持旧行为（独占焦点、短暂打断暂停并恢复、提示音降低音量、耳机断开暂停、其他应用停止不自动恢复）；通话判定依赖系统 `AudioManager.mode`（来电/通话/响铃），若设备未设置该 mode 则回落为「短暂打断」设置；睡眠渐弱进行中不叠加焦点降低音量（避免互相覆盖），暂停/照常播放仍生效；设置保存后对正在出声的播放重算焦点请求，修改设置本身不会自动恢复已被打断暂停的播放，缓冲中/已暂停时在下次播放或恢复时应用；不同厂商音频焦点策略可能存在差异，需真机实测；未新增工具（工具中心仍 125 项）、未新增依赖/权限/Service/资产；按约束本轮未编译 / 未打包，静态核对不能替代编译与真机验收。详情见 `CHANGELOG_v2.6_R94.md`、`reports/ROUND324_R94_REFERENCE_MUSIC_FOCUS_20261225.md`。

- **R93 增强（参考版 1.1.5 音乐缓存设置 / 边听边缓存与动态上限）**：参考 1.1.5 `music_cache_*`（13 条中文文案）语义，新增 `media/MusicCache.kt`（13 条文案、64 MB–2 GB 校验、自定义 MB 输入、字节格式化、无上限保留 512 MB 系统可用空间策略与运行时配置快照）、`media/MusicCacheEvictor.kt`（按实时上限驱逐的动态 LRU `CacheEvictor`，无需释放/重建 `SimpleCache`）与 `media/MusicCacheSheet.kt`（「我的 → 偏好与维护 → 缓存设置」：边听边缓存开关、128 MB / 256 MB / 512 MB / 1 GB / 无上限 / 自定义上限、当前音频缓存占用、二次确认「清除缓存」）；`MediaPlaybackRepository` 通过 `DataSource.Factory` 按开关决定是否走缓存、动态上限随写入实时生效，固定上限调低时按 key 安全裁剪已有缓存；`MusicMineScreen` 原有清理临时缓存会先安全清理音频缓存并跳过 `music_cache` 目录。**明确限制**：仅音频流缓存受开关与上限控制，歌词/封面仍由既有缓存机制管理；「边听边缓存」关闭对下一次创建数据源生效（当前正在播放的曲目可能沿用已建立的缓存数据源）；无上限时按「当前缓存 + 可用空间 - 512 MB」动态计算驱逐上限；默认仍为开启 + 512 MB（`qf_music_cache`），旧缓存与播放行为兼容；纯本机设置、不联网；不复制 APK 内代码或资源；未新增工具（工具中心仍 125 项）、未新增依赖/权限/Service/资产；按约束本轮未编译 / 未打包，静态核对不能替代编译与真机验收。详情见 `CHANGELOG_v2.6_R93.md`、`reports/ROUND323_R93_REFERENCE_MUSIC_CACHE_20261225.md`。

- **R92 增强（参考版 1.1.5 播放队列面板 / 查找分组与上限）**：参考 1.1.5 `music_queue_*`（18 条中文文案）语义，新增 `media/MusicQueuePanel.kt`（18 条文案、已播放/正在播放/接下来播放/其他歌曲分组、队列查找、上限裁剪保留当前曲、侧栏宽度钳制与补链失败状态）、`media/MusicQueuePanelSheet.kt`（右侧可调宽侧栏：拖动分隔条调整并记住宽度、清空队列、定位到当前播放、队列上限 不限/50/100/200/500、全部收藏、存为自建歌单、3 秒撤销移除）并替换 `media/MediaPlayerScreen.kt` 旧队列面板；`MediaPlaybackRepository` 与 `MusicQueuePrefetcher` 接入本机队列上限，达到上限提示「播放队列已满 / 已达上限 N 首」，在线歌单其余歌曲全部取链失败提示「歌单其余歌曲载入失败」。**明确限制**：纯本机设置与队列操作、不联网取数；不复制 APK 内代码或资源；未新增工具（工具中心仍 125 项）、未新增依赖/权限/Service/资产；旧播放列表与续播记录保持兼容；按约束本轮未编译 / 未打包，静态核对不能替代编译与真机验收。详情见 `CHANGELOG_v2.6_R92.md`、`reports/ROUND322_R92_REFERENCE_MUSIC_QUEUE_PANEL_20261225.md`。

- **R91 增强（参考版 1.1.5 歌单管理 / 编辑整理与批量选歌）**：参考 1.1.5 `music_playlist_*`（37 条中文文案）语义，新增 `media/MusicPlaylist.kt`（37 条文案 + 命名、草稿脏检查、去重增删、重排/倒序与添加结果判定纯逻辑）、`media/MusicPlaylistEditorSheet.kt`（新建/编辑歌单：名称、简介、封面本地图片或跟随歌曲，未保存更改「保存更改？」放弃确认）与 `media/MusicPlaylistSongPickerSheet.kt`（选择目标歌单 + 本地歌曲多选，已在歌单歌曲标为「已在歌单」并禁用）；升级 `media/LocalPlaylistRepository.kt`（向后兼容旧记录，增加简介/封面/更新时间与批量增删、替换顺序、移动、倒序、复制）与 `media/PlaylistScreen.kt`（歌单列表「全部添加到歌单」「以所选歌曲创建」、详情页「编辑歌单」「添加歌曲」「整理歌曲」「另存为自建歌单」，整理模式支持勾选「从歌单移除」、上移/下移「自定义顺序」与「倒序」）。**明确限制**：纯本地功能、不联网；不复制 APK 内代码或资源；未新增工具（工具中心仍 125 项）、未新增依赖/权限/Service/资产；旧版本地歌单 JSON 无损读取；按约束本轮未编译 / 未打包，静态核对不能替代编译与真机验收。详情见 `CHANGELOG_v2.6_R91.md`、`reports/ROUND321_R91_REFERENCE_MUSIC_PLAYLISTS_20261225.md`。

- **R90 增强（参考版 1.1.5 播放列表 / 多播放队列）**：参考 1.1.5 `music_queues_*`（21 条中文文案）语义，新增 `media/MusicQueues.kt`（21 条文案、列表模型与纯逻辑：默认列表、最多 10 个、至少保留 1 个、新建空白、复制当前、自动编号、切换、重命名、删除顺延、当前队列同步）、`media/MusicQueueStore.kt`（本机 `qf_music_queues_v1` SharedPreferences + JSON 持久化）与 `media/MusicQueuesSheet.kt`（播放列表面板），并在 `media/MediaPlayerScreen.kt` 的播放队列面板底部新增「播放列表」入口与播放页接线：支持「新建空白列表」「复制当前列表」「在新播放列表中播放」「切换到此列表」「重命名」「删除播放列表」二次确认；当前播放队列的歌曲与当前序号实时同步进正在使用的列表并落盘。**明确限制**：纯本机功能、不联网；不持久化播放进度（刚载入队列时播放器时长未知，避免进度归零）；新建空白列表会停止当前播放；空队列不覆盖已保存列表；未新增工具（工具中心仍 125 项）、未新增依赖/权限/Service/资产；按约束本轮未编译 / 未打包，静态核对不能替代编译与真机验收。详情见 `CHANGELOG_v2.6_R90.md`、`reports/ROUND320_R90_REFERENCE_MUSIC_QUEUES_20261225.md`。

- **R89 增强（参考版 1.1.5 睡眠定时增强）**：参考 1.1.5 `music_sleep_*`（13 条中文文案）语义，新增 `media/MusicSleep.kt`（文案、配置边界、结束时间/延长/渐弱/提醒纯计算）与 `media/MusicSleepSheet.kt`，升级 `media/MusicSleepTimer.kt` 与播放页定时入口：时长 10/20/30/45/60/90 分钟、渐弱停止 0/10/20/30/60 秒（结束前按剩余时间线性降低音量）、结束前提醒 0/1/3/5 分钟（已授予通知权限时经既有媒体通知渠道发送普通通知）、进行中显示「HH:mm 停止播放」并支持延长 5/10/20/30 分钟、重新定时、取消定时；配置存本机 `qf_music_sleep_v1`，越界/损坏值统一收敛；计时仍为进程级单例，离开播放页继续计时，到点暂停并恢复音量；「更多」面板保留快捷时长并新增「渐弱与提醒设置」入口。**明确限制**：纯本机功能、不联网；结束前提醒未授权时仅在播放页内提示（不新增权限）；进程被回收后计时不保留；本轮仅升级音乐播放页，电台/影厅各自定时不变；未新增工具（工具中心仍 125 项）、未新增依赖/权限/Service/资产；按约束本轮未编译 / 未打包，静态核对不能替代编译与真机验收。详情见 `CHANGELOG_v2.6_R89.md`、`reports/ROUND319_R89_REFERENCE_MUSIC_SLEEP_20261225.md`。

- **R88 增强（参考版 1.1.5 听歌报告）**：参考 1.1.5 `music_report_*`（33 条中文文案）语义，新增 `media/MusicReport.kt`（周/月/年周期与上一期/下一期、Room `preview_usage` 只读 media 会话聚合、新歌/新歌手、时段/星期/月份分布、第一首/听得最多的一天/最晚的一次/单曲循环/榜单/上期对比）、`media/MusicReportImage.kt`（本地 Canvas 1080×1440 PNG 分享图，缓存到 `cache/logs/music_report/` 并复用既有 FileProvider）与 `media/MusicReportScreen.kt`；在「音乐 → 我的 → 你的音乐」新增「听歌报告」入口（路由 `music_report`）。数据源复用既有 Room `preview_usage` 播放会话（`PreviewUsageDao.mediaSessionsBetween` 只读 media 类型，无 schema 迁移），歌手元数据按 URI/歌名关联最近播放，关联不到如实显示未知歌手。**明确限制**：纯本机、不联网、无需登录；清除最近播放不会删除报告会话；「新歌/新歌手」按本机首次出现定义；时长按分钟向上取整；分享脚注使用「清风工具箱 · 听歌报告」而非参考品牌；未新增工具（工具中心仍 125 项）、未新增依赖/权限/Service/资产；按约束本轮未编译 / 未打包，静态核对不能替代编译与真机验收。详情见 `CHANGELOG_v2.6_R88.md`、`reports/ROUND318_R88_REFERENCE_MUSIC_REPORT_20261225.md`。
- **R87 增强（参考版 1.1.5 歌词偏移持久化）**：参考 1.1.5 `music_lyrics_offset_*` 文案语义，新增 `media/LyricsOffsetStore.kt`，把播放页歌词页原本仅本次播放的内存态偏移升级为本机 SharedPreferences 持久化：支持「全部歌曲偏移」与「单曲偏移」叠加生效，歌词页保留 `-0.2s / +0.2s / 归零` 快捷调整并新增「偏移设置」弹窗（全局与单曲调整、`已调整 N 首`、本曲生效偏移、「清除全部单曲偏移？」二次确认，仅清单曲并保留全局）。单曲键：本地 `content://` / `file://` 曲目按 URI 绑定，在线曲目按归一化「歌名 + 歌手」绑定（同一首歌跨音源共享）；偏移限制在 ±10 秒内、单曲最多 500 首，损坏 JSON 回退默认。**明确限制**：纯本机功能，不联网、不上传；未新增工具（工具中心仍 125 项）、未新增依赖/权限/Service/资产；按约束本轮未编译 / 未打包，静态核对不能替代编译与真机验收。详情见 `CHANGELOG_v2.6_R87.md`、`reports/ROUND317_R87_REFERENCE_LYRICS_OFFSET_20261225.md`。
- **R86 增强（参考版 1.1.5 音乐每日推荐）**：参考 1.1.5 `music_daily_*` 文案语义，新增 `media/MusicDailyPicks.kt` 与 `media/MusicDailyScreen.kt`，在发现页推荐频道和「音乐 → 我的 → 你的音乐」新增「每日推荐」入口（路由 `music_daily`，工具中心仍 125 项）。按本机播放历史、收藏、本地曲库生成今日推荐（每日 10/20/30 首、探索比例 0/20/40）；提供可解释推荐理由（常听歌手 / 偏好风格 / 重温收藏 / 热门推荐 / 新歌推荐 / 适合时段 / 与《X》相似 / 探索 X / 探索新歌手）、口味画像、风格偏好三态、单曲「不想听这首 / 不再推荐该歌手 / 不再推荐某风格」、「换一批」与「清除听歌记录与学习结果」二次确认。**明确限制**：完全本地生成，不联网、不接入 MusicFree 插件（设置内如实标注「已停用的插件」）、不做音频声学识别（风格按标题/歌手/专辑关键词估算）；完播率当前无历史记录，如实显示「暂未记录」；在线收藏按单曲取链播放，本地歌曲按本地队列连播；未新增依赖/权限/Service/资产；按约束本轮未编译 / 未打包，静态核对不能替代编译与真机验收。详情见 `CHANGELOG_v2.6_R86.md`、`reports/ROUND316_R86_REFERENCE_MUSIC_DAILY_PICKS_20261225.md`。
- **R85 增强（参考版 1.1.5 电台 + 电台悬浮球）**：新增 `media/RadioStations.kt`、`media/RadioFloatingBall.kt`、`media/RadioScreen.kt`，工具中心新增「在线电台」（124 → 125，路由 `tool_radio`）。接入公开 Radio Browser 目录（国内/国际热门、名称搜索，公开镜像回退），支持本机收藏、最近收听与自定义直播流（仅 http/https，本机最多 100 收藏 / 30 最近 / 50 自定义）；页面内单一 ExoPlayer 播放直播流并提供播放/暂停、缓冲/失败提示与 15/30/60 分钟定时关闭。迷你播放条可「收回悬浮球」变为 58dp 可拖动圆形球，点击「展开播放控制」显示 268dp 紧凑面板，支持播放/暂停、「打开播放器」「关闭悬浮球」与「收回悬浮球」，返回键按「面板 → 悬浮球 → 退出页面」逐层处理。参考 参考版 1.1.5 字符串（`radio_floating_ball_expand` = 展开播放控制、`radio_floating_ball_collapse` = 收回悬浮球，以及既有 `radio_floating_ball_open` / `radio_floating_ball_close`），为自有 Kotlin/Compose 实现，未复制 APK 内代码或资源。**明确限制**：悬浮球仅限电台页面内，离开页面即释放播放器，不申请系统悬浮窗 / 不提供后台播放；未接入外部插件系统（`music_daily_plugin_off` 留待后续）；未新增依赖/权限；按约束本轮未编译 / 未打包，静态核对不能替代编译与真机验收。详情见 `CHANGELOG_v2.6_R85.md`、`reports/ROUND315_R85_REFERENCE_RADIO_FLOATING_BALL_20261224.md`。
- **R84 增强（参考版 1.1.5 视频小窗）**：参考 1.1.5 新增字符串（`floating_window_video` = 视频小窗、`floating_window_enlarge` = 放大小窗、`floating_window_restore` = 恢复默认大小、`floating_window_hide_controls` = 隐藏控制、`floating_window_show_controls` = 显示控制），新增 `media/VideoFloatingWindow.kt` 并在 `media/VideoCenterScreen.kt` 接线：普通控制栏与全屏底部栏新增「视频小窗」入口，切换后隐藏全屏播放页、保留当前播放条目与浏览页，并在影厅页面内叠加可拖动小窗（默认宽 184dp / 放大 288dp，标题栏拖动并夹紧屏幕安全区，支持放大小窗 / 恢复默认大小、隐藏控制 / 显示控制、播放/暂停、返回播放页与关闭）。小窗复用 `VideoCenterScreen` 已持有的同一个 ExoPlayer，只切换 PlayerView 宿主，不重载视频；返回键按「全屏 → 小窗 → 播放页」顺序处理，关闭小窗时保存进度并暂停。**明确限制**：小窗仅在清风影厅页面内显示，离开影厅即随页面释放；不申请 `SYSTEM_ALERT_WINDOW` 或额外画中画权限，也不替代在线影厅已支持的系统画中画；未新增工具（工具中心仍 124 项）、未新增依赖/权限；参考 1.1.5 字符串但为自有 Kotlin/Compose 实现，未复制 APK 内代码或资源；按约束本轮未编译 / 未打包，静态核对不能替代编译与真机验收。详情见 `CHANGELOG_v2.6_R84.md`、`reports/ROUND314_R84_REFERENCE_VIDEO_FLOATING_WINDOW_20261224.md`。
- **R83 增强（参考版 1.1.5 短剧预约 / 上线提醒）**：参考 1.1.5 新增字符串（`short_drama_release_text` = 已上线，去看看、`short_drama_release_text_count` = 已上线，共 %1$d 集、`short_drama_releases_summary` = %1$d 部预约的短剧已上线）与既有 `short_drama_update_text` / `short_drama_updates_channel` / `short_drama_updates_channel_desc`，新增 `media/ShortDramaReservations.kt` 本地预约层：在 `VideoCmsDetailDialog` 与 `VideoShortDramaScreen` 增加「预约更新 / 已预约」入口（本机 SharedPreferences JSON，最多 60 条），预约时记录单线路最大集数为基线；后续再次看到更大集数时标记已上线，详情弹窗展示「已上线，共 N 集」+「已上线，去看看」（播放首集），竖屏页展示「N 部预约的短剧已上线」摘要、已上线列表弹窗与当前剧集横幅；已授予通知权限时通过「短剧更新」渠道发本地通知（按剧名稳定通知 ID，确认 / 取消预约会撤回），无权限时静默保留应用内提醒。**明确限制**：这是本地集数增长触发的提醒，不是真实上映日程或在线接口数据；未新增工具（工具中心仍 124 项）、未新增依赖/权限；参考 1.1.5 字符串但为自有 Kotlin/Compose 实现，未复制 APK 内代码或资源；按约束本轮未编译 / 未打包，静态核对不能替代编译与真机验收。详情见 `CHANGELOG_v2.6_R83.md`、`reports/ROUND313_R83_REFERENCE_SHORT_DRAMA_RESERVATIONS_20261224.md`。
- **R82 增强（参考版 1.1.5 音乐悬浮球）**：参考 1.1.5 新增字符串（`music_floating_ball_collapse` = 收回悬浮球、`music_floating_ball_expand` = 展开播放控制），新增 `media/MusicFloatingBall.kt`：底部迷你播放条新增「收回悬浮球」入口（暖纸主题为控制行 26dp 按钮，原生 / 液态玻璃 / iOS 主题为封面右上角 26dp 角标），收起为 58dp 可拖动圆形封面悬浮球（向左 / 上拖动、向下 96dp 余量，`clampFloatingBallDrag` 夹紧边界），点击展开 268dp 紧凑播放控制面板（播放/暂停、下一首、打开播放器、关闭播放条、进度条、收回悬浮球）；返回键按「面板 → 悬浮球 → 迷你条」逐层收回。仅音乐模块内显示，不申请系统悬浮窗权限，未做电台悬浮球；未新增工具（工具中心仍 124 项）、未新增依赖；参考 1.1.5 字符串但为自有 Kotlin/Compose 实现，未复制 APK 内代码或资源；按约束本轮未编译 / 未打包，静态核对不能替代编译与真机验收。详情见 `CHANGELOG_v2.6_R82.md`、`reports/ROUND312_R82_REFERENCE_MUSIC_FLOATING_BALL_20261224.md`。
- **R81 增强（参考版 1.1.5 歌词导出 / 导入校验）**：参考 参考版 1.1.5 新增字符串（`music_lyrics_export` / `music_lyrics_export_empty` / `music_lyrics_exported` / `music_lyrics_import_empty`）新增 `media/LyricTransfer.kt` 公共层：把当前歌词导出为 UTF-8 LRC（SAF 保存、默认文件名取歌名）、导入前解码 LRC/QRC/KRC/TTML 并校验能识别出歌词行、空歌词/无法识别/成功/失败提示；**播放页歌词页**新增「导出歌词」（空态提示“这首歌没有可导出的歌词”），本地歌词绑定先校验，无法识别时提示“这个文件里没有认出歌词”并保留原绑定；**歌词工坊**新增「导入歌词 / 导出歌词」按钮，导入后自动解析预览。未新增工具（工具中心仍 124 项）、未新增依赖；参考 1.1.5 字符串但为自有 Kotlin/Compose 实现，未复制 APK 内代码或资源；按约束本轮未编译 / 未打包，静态核对不能替代编译与真机验收。详情见 `CHANGELOG_v2.6_R81.md`、`reports/ROUND311_R81_REFERENCE_LYRICS_TRANSFER_20261224.md`。
- **R80 增强（参考版 1.1.5 剩余生活在线功能）**：参考公开版本 1.1.5（versionName 1.1.5 / versionCode 1010599，已下载校验 SHA-256）新增 6 项生活工具：**每日简报**（60s 读懂世界/农历星期/每日一句/复制与原文/按日缓存）、**历史上的今天**（事件/出生/逝世筛选、展开词条与链接）、**今日热榜**（百度/微博/知乎/头条四榜、5 分钟缓存、限流保留缓存）、**金价行情**（大盘黄金/贵金属、金店/银行/回收空数据如实提示）、**今日油价**（16 省份 92#/95#/98#/0# 与调价趋势、按省缓存）、**铁路余票**（内置 12306 官方站名表 3,423 站离线搜站 + 官方公开接口余票/席别查询、保留上次结果）；修复 R79 工具列表缺少逗号；数据源为 60s API（MIT）与 12306 官方公开接口，需联网并保留缓存；工具中心 118 → 124 项。
- **R79 增强（GitHub 开源清单生活技能直移）**：按公开 GitHub 开源依赖清单新增 **紫微斗数**（直接打包 `SylarLong/iztro` 2.6.5 UMD 脚本，在 QuickJS 离线排盘，十二宫主星/辅煞/杂曜/长生十二神与大限/流年/小限/流月/流日/流时四化）、**六爻纳甲**（按 `bopo/najia` 2.0.1 逐函数移植装卦算法，六亲六神、世应、伏神、变卦与 62 条卦辞）、**配料成分分析**（内置 `qjngbac/FoodGuard` 1.0.8+9 离线种子库，配料解析、添加剂匹配/AP 扣分、NOVA 分类、过敏原提示与 0–100 参考分，并附 `AndyZhuang/opencosmetics` 9,362 条中文名↔INCI 对照）；工具中心 115 → 118，3 个路由由 `life/LifeSkillScreen.kt` 调度。FoodGuard 数据自标为 SEED 种子数据、未含营养评分/食品类别合规判断，仅作筛查参考；按约束本轮未编译 / 未打包，静态核对不能替代编译与真机验收。详情见 `CHANGELOG_v2.6_R79.md`、`reports/ROUND309_R79_LIFE_SKILL_OPEN_SOURCE_20261224.md`。
- **R78 增强（参考版 1.1.4 生活功能离线移植）**：按公开生活功能清单与旧版资料，新增 **经期助手**（周期预测/易孕窗口/症状）、**BMI 计算**（中国/WHO/亚太、体脂/BMR、历史）、**电子木鱼**（计数/目标/7 日统计）、**人生小格**（周格子进度/倒数日）、**今日黄历**与**万年历**（复用 lunar 1.7.9：农历干支/宜忌/十二时辰/月视图）、**亲戚称谓**（关系链推算+词典）、**手持弹幕**（全屏滚动字幕）、**计分板**（双队计分/计时/历史）、**订阅管理**（周期/月均支出/续费）、**秒表**（计次/历史）、**菜谱大全**（内置 HowToCook 374 道离线菜谱，Unlicense）与**生活百宝箱**（油费油耗、随机文案、闲鱼黑话、周公解梦、模拟来电、防晕车）；工具中心 102 → 115，13 个路由统一由 统一生活工具入口调度。在线行情/快递/铁路/热榜/比价/房价/美股/电竞等未接入，详见报告；按约束本轮未编译 / 未打包，静态核对不能替代编译与真机验收。详情见 `CHANGELOG_v2.6_R78.md`、`reports/ROUND308_R78_LIFE_PORT_20261224.md`。
- **R77 增强（开源清单剩余 B/C/D/E 组 #34/#35/#39/#42/#43/#44/#45/#46，开源库直用收尾）**：新增 **SMB 文件浏览**（smbj 0.15.0，SMB2/SMB3 共享目录浏览与 UTF-8 文本预览）、**SSH / SFTP 浏览**（mwiede JSch 2.28.8，仅 SFTP 浏览/预览，不执行 Shell）、**Office 旧版文档**（Apache POI 6.0.0 + poi-scratchpad，读 .xls/.doc/.ppt、CSV→BIFF8 .xls；无 poi-ooxml，不支持 OOXML）、**开源月历**（Kizitonwose Calendar 2.10.1，分页月历 + 既有农历/节气/节日）、**Lua 脚本**（LuaJ 3.0.1，沙箱禁 io/os/package/luajava，3 套示例）、**歌词工坊**（mocharealm lyrics-core 0.4.5 + lyrics-ui 1.0.19，AutoParser 解析 + KaraokeLyricsView 逐字预览）；增强 **快捷入口排序**（Reorderable 3.1.0 长按手柄拖动，保留 ↑↓ 微调）、**阅读统计 7 日趋势**（Vico 3.2.3 折线图；3.3.1 需 compileSdk 37 故锁定 3.2.3）、**看图页缩放**（Telephoto 0.19.0 替换旧 zoomable 1.6.1）。工具中心 96 → 102，`LyricParser.parseAny` 增加 AutoParser 回退。按约束本轮未编译 / 未打包。
- **R76 增强（开源清单 A 组 #33/#36/#37/#38/#40/#41，开源库直用）**：新增 **YAML 工具**（SnakeYAML Engine 2.10：校验统计 / YAML↔JSON / 格式化，重复键检测与中文不转义）、**HTTP 文件服务器**（NanoHTTPD 2.3.1：SAF 目录局域网浏览 / 下载 / 可选 PUT 上传，路径穿越拦截与访问日志）、**UPnP 端口映射**（weupnp 0.1.4：发现 IGD 网关、外网 IP、映射枚举与增删）；**网络诊断 DNS** 接入 dnsjava 3.6.5（A/AAAA/MX/TXT/NS/CNAME/SOA/SRV/CAA/PTR + 系统/Cloudflare/Google 解析器 + TTL/RDATA）；**计算器** 表达式改为 exp4j 0.4.8（新增 `xʸ`、`log10`/`ln`/`log2`）并新增 Commons Math 3.6.1 统计回归面板；**单位换算** 接入 JSR-385 unit-api 2.2 + Indriya 2.2.4，扩充 18 类 / 67 项至 37 类 / 180 项。工具中心 93 → 96。按约束本轮未编译 / 未打包。
- **R75 增强（开源清单 #20/#21/#26–#32）**：新增 **离线词典**（ECDICT + chinese-xinhua + chinese-dictionary 整理为 26.7MB gzip SQLite 内置词库：38,243 英汉、14,810 汉字、304,228 词语、30,895 成语、14,031 歇后语，首次解压到私有目录后全离线查询）、**汉字笔顺**（chanind/hanzi-writer-data 3500 常用字内置包，Canvas 按中线逐笔书写动画，上一笔/下一笔/重播/速度，非常用字在线补字缓存）、**编码配方**（参考 CyberChef Recipe 以 Kotlin 原生实现 28 种链式算子：Base64/Base64URL/Base32/URL/Hex/摩斯/ROT13/凯撒/XOR/MD5/SHA-1/SHA-256/SHA-512/HMAC-SHA256/大小写/反转/去空白/行去重/行排序/JSON/JWT，分步预览与复制）、**局域网发现**（直用 JmDNS 3.6.3 浏览 HTTP/HTTPS/SMB/AirPlay/Cast/打印机等 mDNS 服务并广播本机快传）；UI/系统接入 **backdrop 1.0.6**（液态玻璃胶囊导航 `layerBackdrop` + `drawBackdrop` 真模糊与高光，Haze 回退）、**Miuix squircle 0.9.3**（工具卡片超椭圆背景/裁剪/描边，本地 AAR 调整 minCompileSdk 元数据）、**XXPermissions 28.3**（权限门控跨版本统一请求）、**Flinger 2.1.0**（工具中心/备忘 smooth 惯性滑动）、**multiplatform-markdown-renderer 0.40.2**（备忘 Markdown 原生 Compose 渲染）。工具中心 89 → 93，版本号仍为 2.6 / versionCode 26。
- **R74 增强（ImageToolbox 源码直移 + 音频响度计）**：直接移植 `T8RIN/ImageToolbox` 的 `lib/collages` 拼图库（5000+ 模板目录 `layouts_*.xz`、布局解析、手势画布与导出渲染）新增 **模板拼图**（2–9 张选图、按张数筛模板、拖拽/双指缩放旋转、5 种画布比例、格间距/圆角/底色、2× 高清 PNG）；直接移植 `feature/watermarking` 参数模型并接入 `androidwm 9.0.0`（Apache-2.0，本地 AAR 适配 compileSdk 36）新增 **图片数字水印**（文字平铺、Logo、LSB/FFT 隐藏水印写入与检测、6 种混合模式）；使用现有 FFmpeg `ebur128` 滤镜（libebur128）新增 **音频响度计**（Integrated LUFS / LRA / True Peak / Threshold 与 -14/-16/-23 LUFS 参考差值）。工具中心 86 → 89，版本号仍为 2.6 / versionCode 26。
- **R73 增强（ImageToolbox 源码直移 + 开源库直用）**：新增 **渐变生成器**（直移 `T8RIN/ImageToolbox` `feature/gradient-maker` 的 `UiGradientState`/`UiMeshGradientState`/`AndroidGradientMaker`，线性/径向/扫描/网格渐变、角度/色标/平铺/尺寸、PNG/JPG 导出）、**马赛克拼图**（直移 `feature/photomosaic` 的 `AdaptiveTileLayout`/`PhotomosaicMaker`/`PhotomosaicParams`/`TileMatcher`/`AndroidPhotomosaicMaker`，最多 20 张瓦片平均色匹配、防重复距离、三档输出 PNG）、**图片堆叠**（直移 `feature/image-stacking` 的 `StackImage`/`StackingParams`/`BlendingMode`/`Position` + `AndroidImageStacker` 画布合成，最多 8 层、8 种混合、4 种缩放、5 种对齐、透明底 PNG）与 **4 个快捷设置磁贴**（TileService：打开主界面/渐变/马赛克拼图/图片堆叠，Manifest + 路由白名单）。开源清单落地 4 个 Maven 库直用工具：**手机号解析**（libphonenumber 9.0.46）、**重复规则 RRULE**（lib-recur 0.16.1）、**网页正文提取**（readability4j 1.0.8）、**代码高亮**（highlights-jvm 1.0.0）；工具中心 79 → 86，版本号仍为 2.6 / versionCode 26。重型原生/模型/大数据项如实未引入，清单状态见 `reports/ROUND303_R73_OPEN_SOURCE_PORT_20261223.md`。
- **R72 增强（上游源码直移 + 隐私清理 + 动效）**：新增 **图片对比**（逐字节复制 `T8RIN/ImageToolbox` 的 `CompareAnimationParams.kt` 与 `CompareAnimationRenderer.kt`，Apache-2.0；双图滑动擦除、自动 A/B 往复动画、左右/上下分界、标签开关、PNG/JPG 对比帧导出）与 **音频封面提取**（`AudioCoverResult.kt` 原样复制，`AndroidAudioCoverRetriever` 保留 `MediaMetadataRetriever -> embeddedPicture ?: frameAtTime` 取图流程，输出无损 PNG）以及 **EXIF 隐私清理**（基于 AndroidX ExifInterface 官方开源库，列出设备/GPS 等字段，支持仅清除 GPS 与设备信息保留画质或全部清除重新编码）。R71 两页保存改为 IO 线程编码并新增恢复默认；主题色板切换加入 280ms 动画、歌词激活行改为弹簧并遵循动效开关。两项上游移植沿用 ImageToolbox 许可副本，无新增依赖。
- **R71 增强（上游源码直移）**：新增 **截图套壳**（原样复制 `T8RIN/ImageToolbox` 的 `ScreenshotFramingBitmapRenderer.kt`，并移植 30 套渐变预设颜色与宽高比模型，Apache-2.0；渐变/纯色背景、自定义 `#RRGGBB`、留白/圆角/阴影、10 种画布比例、实时预览与 PNG/JPG 导出）与 **图片切割合并**（复制 `image-cutting` 的 `CutParams.kt` 与 `AndroidImageCutter` 核心算法，Apache-2.0；垂直/水平区间滑块、去中段拼接或反选仅留条带、1/3 快捷区间、实时预览与 PNG/JPG 保存）。两项均接入工具中心「设计」与路由，无新增依赖。
- **R70 增强（上游源码直移）**：新增 **文件签名**（原样复制 `PersonX-46/CryptX` 的 `KeyLoader.kt / Signer.kt / Verifier.kt` 到 `com.example.cryptography.signature`，MIT；RSA-4096 密钥对生成与 PKCS#8/X.509 PEM 保存、SHA256withRSA 流式签名与验签、`.sig` 导出与 Base64 复制；本页只补 SAF 选文件与 cacheDir 临时副本，单文件上限 512MB）与 **图片切分**（直接移植 `T8RIN/ImageToolbox` `image-splitting` 的 `SplitParams` 与 `AndroidImageSplitter` 切分/逐格尺寸算法，Apache-2.0；1–10 行/列、自定义占比、按宽高比推算、网格分线预览、PNG/JPG 质量与 SAF 文件夹保存）。两项均已接入工具中心、路由与公告，无新增依赖。
- **R69 增强（上游源码直移）**：新增 **ASCII 字符画**（直接移植 `T8RIN/ImageToolbox` 的 `ASCIIConverter.kt`，Apache-2.0；8 套字符梯度、字号/反相、文本复制与 TXT/PNG 导出）与 **文件隐写**（直接移植 `PersonX-46/CryptX` 的 `SteganographyUtils.kt`，MIT；任意文件 + 文件名写入 PNG 蓝通道 LSB、容量校验、提取还原；仅修复上游容量重复除 8/非法头/提取内存三处问题，格式不变）。许可证副本加入 `licenses/` 与 `assets/licenses/`，无新增依赖。
- **R68 增强（视频叠加）**：视频处理新增 **文字水印**（6 位置 / 3 字号 / 3 颜色 / 半透明底，本机字体渲染中文）、**图片水印**（PNG/JPG、6 位置、3 档大小、20%–100% 不透明度，按显示宽度缩放适配旋转视频）与 **背景音乐**（循环铺满、音量可调、保留原声混音或替换原声，画面直接复制 + AAC 128k）。参考 EpMedia/RxFFmpeg 配方方向用现有 ffmpeg-kit 自实现，无新增依赖。
- **R67 增强（新增工具 + 音频补全）**：新增 **图片隐写**（PNG 像素 LSB 隐藏/提取 UTF-8 文字、容量提示、损坏校验，全程离线，参考 CryptX 方向自研）；**音频工具箱**新增倒放、淡入淡出（1/2/3/5 秒）与混音（amix 多轨叠加），合并/混音支持多选追加与移除。无新增依赖。
- **R66 增强（新增工具）**：新增 **音频工具箱**（格式转换 / 压缩 / 裁剪 / 变速 / 多文件合并，本地 FFmpeg，码率与采样率可选）与 **WebDAV 云备份**（坚果云 / Nextcloud / InfiniCLOUD，手动上传保留最近 3 版、列表恢复与删除、密码 Keystore 加密、冲突保留本机较新数据）。按 `ROUND281_GITHUB_OPEN_SOURCE_PORT_20261213.md` 开源补缺清单实现，分别参考 EpMedia/RxFFmpeg 配方与 Sardine WebDAV 方向，无新增依赖。
- **R65 增强**：主题套装新增本地收藏与「收藏」筛选；阅读统计新增历史最长连续天数与热力图「复制统计」摘要；最近播放累计同曲播放次数并新增「最近播放 / 最常播放 / 按歌名 / 按时长」排序与累计播放次数/总时长汇总。
- **主题工作室（R64）**：一键主题套装新增 8 个筛选（全部 / 浅色 / 深色 / 液态玻璃 / 圆角 / 原生 / 暖纸 / 清朗），标题右侧实时显示筛选套数；12 套套装点卡即用。
- **阅读热力图**：支持 **30 天 / 90 天**切换（本地 120 天历史，90 天网格在弹窗内滚动）；点选色块查看当天日期、星期、阅读时长、目标完成百分比与差值；今日目标快捷档位扩为 15 / 30 / 45 / 60 / 90 分钟循环。
- **音乐最近播放**：新增歌曲/歌手/专辑本地搜索与「全部 / 今天 / 近 7 天 / 近 30 天」时间筛选、筛选计数与空结果一键重置。
- **前序 2.6 增强**：12 套主题套装（新增樱雾玻璃、海盐圆角、琥珀晴日、紫夜原生）、30 天阅读热力图、快捷入口调整顺序（R63）；首页三键胶囊动作栏、8 套主题套装、音乐动效与迷你播放器律动、7 日阅读统计与自动翻页（R62）；MT 风格双窗口文件浏览器、本地存储面板与 APK 分析器（R61）；听歌识曲、全版本权限适配（R60）；全功能审计、视频滤镜/进制转换/WOL/相册识码（R59）；内置天气地图与影厅取链（R58）。
- 详细变更见 `CHANGELOG_v2.6_R106.md`、`CHANGELOG_v2.6_R105.md`、`CHANGELOG_v2.6_R104.md`、`CHANGELOG_v2.6_R103.md`、`CHANGELOG_v2.6_R102.md`、`CHANGELOG_v2.6_R101.md`、`CHANGELOG_v2.6_R100.md`、`CHANGELOG_v2.6_R99.md`、`CHANGELOG_v2.6_R98.md`、`CHANGELOG_v2.6_R97.md`、`CHANGELOG_v2.6_R96.md`、`CHANGELOG_v2.6_R95.md`、`CHANGELOG_v2.6_R94.md`、`CHANGELOG_v2.6_R93.md`、`CHANGELOG_v2.6_R92.md`、`CHANGELOG_v2.6_R91.md`、`CHANGELOG_v2.6_R90.md`、`CHANGELOG_v2.6_R89.md`、`CHANGELOG_v2.6_R88.md`、`CHANGELOG_v2.6_R87.md`、`CHANGELOG_v2.6_R86.md`、`CHANGELOG_v2.6_R85.md`、`CHANGELOG_v2.6_R84.md`、`CHANGELOG_v2.6_R83.md`、`CHANGELOG_v2.6_R82.md`、`CHANGELOG_v2.6_R81.md`、`CHANGELOG_v2.6_R80.md`、`CHANGELOG_v2.6_R79.md`、`CHANGELOG_v2.6_R78.md`、`CHANGELOG_v2.6_R77.md`、`CHANGELOG_v2.6_R76.md`、`CHANGELOG_v2.6_R75.md`、`CHANGELOG_v2.6_R74.md`、`CHANGELOG_v2.6_R73.md`、`CHANGELOG_v2.6_R72.md`、`CHANGELOG_v2.6_R71.md`、`CHANGELOG_v2.6_R70.md`、`CHANGELOG_v2.6_R69.md`、`CHANGELOG_v2.6_R68.md`、`CHANGELOG_v2.6_R67.md`、`CHANGELOG_v2.6_R66.md`、`CHANGELOG_v2.6_R65.md`、`CHANGELOG_v2.6_R64.md`、`CHANGELOG_v3.3.md`（历史记录文件）等；构建与签名见 `BUILD.md`，签名材料与密码不进版本库。
- 静态检查与 Release 编译不能替代真机验收；图片对比、音频封面提取、EXIF 隐私清理、R71 两页保存优化、主题过渡与歌词动效，以及此前各轮新增能力均尚未真机实测，本轮未新增 layoutlib 截图。

## 上一个版本（v3.2 / versionCode 32）

- 首页顶栏功能区重做为**三键胶囊动作栏**：天气（含温度/城市）、公告、设置均有图标 + 文字与 42dp 触控高度，按压缩放；液态玻璃、iOS、原生与暖纸自动适配配色和描边。
- 主题工作室新增 **8 套一键主题套装**（极夜玻璃、晨雾玻璃、暖纸书卷、夜读暖纸、晴空圆角、纯黑清朗、松林清朗、墨黑原生）：点卡片即应用风格/配色/深浅/圆角/导航/玻璃/动效/字体整套组合，可继续手动微调；自定义方案与 `.qftheme` 导入会清除套装标记。
- 音乐动效增强：顶栏标题切换过渡、播放中均衡器遵循应用动效开关；迷你播放器加入 4 柱律动条（暂停/关闭动效时静止）、标题与播放/暂停图标过渡、平滑进度条并去掉默认停靠圆点；暖纸迷你条同步加入律动条、标题过渡与进度末端圆点。
- 阅读器：阅读中心统计卡新增 **7 日阅读柱状图、连续阅读天数与累计分钟**（本地按日历史最多 120 天，兼容旧版今日数据）；新增 **自动翻页**（关闭/5/10/15/30 秒，右下角倒计时胶囊可点按重新计时，呼出菜单/打开设置/选字/后台暂停），阅读设置与默认偏好加入「快捷排版方案」四档。
- Bug 修复：顶栏均衡器无限动画无视动效开关、主屏迷你播放器入场/退场未遵循动效开关、Material3 进度条默认停靠圆点、浅色套装卡白字压浅底。
- 开源参考：阅读统计/自动翻页参考 `gedoor/legado`（约 47,438★，无许可证声明）与 `readest/readest`（约 27,546★，AGPL-3.0）的信息布局；迷你播放器律动/进度交互参考 `RetroMusicPlayer`（约 5,449★，GPL-3.0）。均为 clean-room 思路借鉴，未复制其源码或资源，详见 `THIRD_PARTY_NOTICES.md` 第二十六节。
- 静态检查、单测（184/184）与 layoutlib 预览渲染不能替代真机验收；自动翻页与动效观感尚未真机实测。
- 详细变更见 `CHANGELOG_v3.2.md`；v3.2 主题套装卡修复后的预览图未重渲染（Release 编译已包含修复）。

## 上一个版本（v3.1 / versionCode 31）

- 文件浏览器按 MT 管理器解包样张重做为**双窗口主界面**：暗色路径顶栏、左右双窗口 + 渐变分隔线、底部 5 个等距无文字图标；文件按类型整块着色，支持列表/网格、排序/筛选、双窗口各自前进/后退历史与选中操作。
- 新增 MT 风格「本地存储与文件夹」面板与 MT 风格 APK 分析器；仅借鉴布局与视觉语言，不含 MT 源码、专有图标或品牌素材。
- 详细变更见 `CHANGELOG_v3.1.md`。

## 上一个版本（v3.0 / versionCode 30）

- 音乐新增「听歌识曲」：6 秒麦克风 PCM 采集，本机 WebView 运行 afp.wasm 生成声学指纹，调用网易云音频匹配接口返回歌曲；入口位于音乐顶栏、发现页动画卡片与「我的」页，支持结果试听与进入播放。桌面 Chromium 端到端链路已验证，真机 WebView/麦克风采集待实测。
- 音乐 UI 与动效增强：顶栏「识曲」胶囊与播放中均衡器跳动、发现页流光声波识曲横幅、听歌识曲页黑胶旋转/声波呼吸/实时波形/结果入场动画。
- 权限体系按 Android 版本适配：权限中心覆盖定位、闹钟（含 Android 12+ 准时闹钟与 Android 14+ 全屏提醒）、步数、相机、麦克风、音频库（Android 13+ READ_MEDIA_AUDIO）、所有文件访问（Android 11+）与安装未知应用（Android 8+）；首次进入直接弹系统权限框，永久拒绝跳系统设置，系统设置返回自动刷新。
- 新增「APK 分析器」：自研 MT 风格子集，解析 APK 清单、签名证书、组件、权限、ZIP 结构与条目分类并支持按项提取。
- 版本沿革：v2.9 全功能审计、视频提亮/对比度/降噪/倒放、进制转换、Wake-on-LAN、相册识码；v2.8 内置纯应用天气地图与清风影厅取链；v2.7 液态玻璃真模糊、排行榜入口与逐字歌词平滑时钟。

## 上一个公开版本（v2.3）

- 当前源码基线：Round228（2026-12-10；基于 Round227）。本轮把文件快传从 LocalSend 兼容实现替换为 **FastShare v1 直连协议**：UDP 39772 发现、TLS 1.2/1.3 证书指纹固定、TCP 39771 控制帧与 1 MiB 文件块、断点续传、逐文件 SHA-256、MediaStore 发布到 `Download/清风快传`。旧 `localsend-core` 模块、HTTP 53317 兼容通道、PIN 和严格兼容模式已移除；发送/接收/记录页保留，接收设置改为自动接收开关，设备详情展示直连 TLS 指纹。协议移植自 `XNova65/XNova-FastShare`（MIT），版权头与许可文本已保留。未完成双机真机互传和 Windows 端互通验收；详细边界见 `reports/ROUND228_FASTSHARE_DIRECT_TRANSFER_20261210.md`。
- 本次版本升级同步更新 Gradle 应用元数据、`AppVersion`、应用内公告、User-Agent 标识和发布文档。
- 详细变更见 `CHANGELOG_v2.3.md` 与 `docs/release/RELEASE_NOTES_v2.3.md`。
- 当前未完成双设备/真机功能验收；R228 已完成 `:app:compileDebugKotlin` 与 `:app:assembleDebug`。请勿将 debug APK 或源码包误认为已完成设备验收的正式发行 APK。

## Round134：可构建基线与 JVM 测试起步（2026-12-03）

- **构建可移植性**：移除 `gradle.properties` 中硬编码的 `android.aapt2FromMavenOverride=/opt/android-sdk/build-tools/35.0.0/aapt2`。该路径只适用于某台 Linux 机器，在 Windows/macOS 或其他 SDK 布局上会直接导致构建失败；AAPT2 改由 Android Gradle Plugin 自动解析。
- **JVM 单元测试**：新增 `app/src/test/java/com/toolbox/allinone/` 下三组测试——`UpdaterVersionTest`（语义化版本比较、预发布、非法版本回退）、`ReaderSourceResponseDecoderTest`（BOM、GBK、gzip、zlib/raw deflate、压缩与解压上限、未知编码）、`MusicLogSanitizerTest`（URL/Authorization/token/Cookie/换行注入脱敏）；`app/build.gradle.kts` 增加 JUnit 4.13.2 测试依赖。这些测试不依赖模拟器或真机。
- **CI**：新增 `.github/workflows/android-ci.yml`，使用 JDK 17、Android SDK 36 与 Gradle 9.0.0（通过 `gradle/actions/setup-gradle` 安装，避免依赖腾讯镜像 Wrapper），执行 `:app:assembleDebug` 与 `:app:testDebugUnitTest`，上传 debug APK 与测试报告。
- **工程文档**：新增 `BUILD.md`（环境、构建、单测、Lint、签名、常见错误）与 `.gitignore`（排除 `local.properties`、签名材料、`build/`、`.gradle/`、Python 缓存）。
- **YunX schema**：`feature-yunx` 的 `AppDatabase` 由 `exportSchema = false` 改为 `true`，schema 输出到 `feature-yunx/schemas/`，为后续迁移回归提供依据。
- **编译修复（本轮首次真实编译暴露）**：`kotlinOptions` 在 Kotlin 2.4 中已升级为错误，改用 `kotlin { compilerOptions }`；`WRITE_EXTERNAL_STORAGE@maxSdkVersion` 与 `feature-yunx` 清单冲突，App 清单加 `tools:replace`；Room 2.6.1 的 KSP 处理器在 Kotlin 2.4 下处理 `suspend` + `Unit` 的 `@Query` 时抛 `unexpected jvm signature V`，Room 升级到 2.8.5，App 的 Room 注解处理从 KAPT 迁移到 KSP；另修复 11 个此前从未编译过的源码错误（`ExploreEntry` 字段访问、Reader 局部函数前向引用、`takeLast` 用在 Set、缺失 `Locale`/`JSONObject`/`fromJsonObject` 导入、`TextView.setTextIsSelectable`、`Intent.data` 被外层同名字段遮蔽等）。
- **实测结果**：`:app:assembleDebug` 通过（5 分 48 秒），产出 约 220 MB debug APK（`com.toolbox.allinone`，versionCode 5 / versionName 2.3）；`:app:testDebugUnitTest` 通过，19/19，0 失败。约 220 MB 体积与 `ffmpeg-kit-full`、`isMinifyEnabled=false`、无 ABI splits 的既有判断一致，正式包体积仍需处理。
- **边界**：本轮不修改业务逻辑、UI、传输协议、Room Entity/DAO、YunX 下载 URL 或旧任务数据；不提升版本号；因无用户可见变化，未修改应用内公告。真机、双设备、真实账号未执行；`:app:lintDebug` 已执行但未通过（80 errors/950 warnings）。

## Round133：视频直链离线下载与 AI 开发交接（2026-12-03）

- 视频播放页的播放设置增加“下载到本机”，将符合规则的单文件渐进式视频直链交给 Android `DownloadManager`，保存到 `Movies/清风影厅/`。
- 仅支持 MP4/M4V/MKV/MOV/WebM/AVI/TS/3GP/MPEG/MPG；HLS/DASH manifest、本地媒体和未知扩展名拒绝。请求头和同源凭据范围经过限制；系统通知负责下载完成状态。
- 当前没有应用内下载任务列表、分片合并、HLS/DASH 离线、DRM 或转码。静态源码契约 16/16；播放器布局 12/12、视频 IO 13/13、导航 6/6、阅读/视频动效 12/12、Round66 UI 18/18、阅读/视频 UI 回归 11/11。
- 新增 `docs/AI_DEVELOPMENT_MASTER_GUIDE.md` 与 `docs/AI_HANDOFF_ROUND133.md`，整理历史记录、维护工具和源码目录；Android Gradle 编译、APK 和真机下载测试由用户本地执行，本轮未执行。

## Round132：天气数据源诊断与缓存状态优化（2026-12-02）

- 天气设置页可对当前编辑的 Provider 配置执行只读实时连通性测试，显示实际来源、耗时、HTTP 状态与备用源结果；测试不会保存配置或覆盖 API Key，错误摘要对密钥和完整 URL 脱敏。
- 天气主页基于本次真实请求结果显示数据来源，并区分主源回退、分项接口失败和数据源不支持。小时、逐日、AQI、官方天气预警及生活指数不会把请求失败伪装成“不支持”或正常空数据；成功获取空预警与预警接口不可用分开处理。
- 缓存同时保存诊断信息，兼容没有诊断字段的旧缓存；明确显示上次成功天气及缓存时间。没有接入 MET Norway，没有改变 Provider 凭据槽位和许可策略。
- 专项天气诊断 20/20，定位 13/13，播放/天气/闹钟 31/31，Round58 首页天气/小组件/文件 16/16，Round131 文件安全 13/13；静态门禁 XML 151/151、资源引用错误 0、重复路由 0。天气 Models/Service/Cache 使用 Kotlin 1.9 + 轻量 Android/JSON stub 独立编译通过；此项不代表 Android App/Compose 编译通过。用户负责 Android 编译，本轮未运行 Gradle 或 APK 构建。

## Round130：YunX 八平台转存目录选择清风化（2026-12-02）

- 夸克、迅雷、百度、139、UC、123、115、光鸭八个平台的转存步骤统一复用内嵌目标摘要：动态显示根目录到当前目录的完整路径，以及当前目录子文件夹数量。
- 转存目录行在清风内嵌模式下沿用解析结果页的文件类型徽标与轻量描边；目标路径卡片和数量标签支持简体中文、繁体中文、英语、法语与日语。
- 仅增加 Compose 展示参数和资源，不替换任何平台目录 ViewModel、目录 ID、面包屑/上级导航、重试或原有 `saveToCloud` 调用；独立 YunX 默认样式不变。
- Round130 专项源码契约 42/42；Android 全工程编译、APK、真机与真实平台转存验收未完成。

## Round129：YunX 解析结果与取链弹窗清风化（2026-12-02）

- 清风内嵌解析结果页新增平台来源与当前目录摘要；文件列表按文件夹、图片、视频、音频、文本、文档、压缩包和安装包标记类型，并为列表卡片增加轻量描边。
- 取链弹窗展示来源平台、普通直链/HLS 类型和已知文件大小；原始 `downloadUrl` 仍原样显示、复制，开始下载继续调用原有 `ResolveViewModel.startDownload`。
- 新展示仅在 `embeddedInToolbox=true` 时生效，独立 YunX 默认行为不变。未修改 `ShareFile`、`DownloadLink`、`DownloadTaskEntity`、下载 URL、旧下载记录、Room schema 或迁移；不新增 URL 字段加密。
- Round129 专项契约 14/14；历史回归与静态门禁结果见 `reports/ROUND129_YUNX_SHARE_DETAIL_20261202.md`。Android 全工程编译、APK、真机 UI 和真实网盘验收未完成。

## Round128：YunX 下载任务卡片与状态展示优化（2026-12-02）

- 清风内嵌下载任务卡片增加状态徽标，区分等待中、下载中、暂停、失败、完成和合并中；在有可计算进度时显示百分比，仍保留原有状态描述、实时速度/剩余时间与失败原因。
- 文件夹下载组、组内子任务行和独立任务卡片在内嵌模式下统一圆角与细描边，独立 YunX 模式保持原样。
- 仅修改 Compose 展示层。暂停、继续、重试、删除、批量操作、文件夹展开/收起、APK 安装、打开文件和调试入口未改；不修改下载 URL、DownloadTaskEntity、旧任务、Room schema 或迁移。
- Round128 专项 UI 契约与历史回归结果见 `reports/ROUND128_YUNX_DOWNLOAD_STATUS_CARDS_20261202.md`；Android 全工程编译、APK、真机 UI 和真实网盘下载验收未完成。

## Round127：YunX 三个核心工作区清风化（2026-12-01）

- 清风内嵌模式的解析输入页新增分享链接解析说明卡，帮助用户识别链接解析、提取码与后续文件操作流程；原有剪贴板检测、提取码自动识别、解析 ViewModel 和解析动作保持不变。
- 账号页新增“网盘账号中心”说明区，解释平台登录状态、账号切换与空间信息；原有平台登录、账号管理、多账号、排序、隐藏未登录、云盘浏览与下载回调保持不变。
- 下载页在空列表和任务列表状态均增加“下载任务”说明区；暂停、继续、重试、删除、批量操作、文件夹任务分组和调试入口保持不变。
- 新增展示仅由 `embeddedInToolbox` 控制，独立 YunX Activity 默认不展示新增说明区。没有改动解析器、账号凭证、下载任务数据模型、原始下载 URL、旧下载记录、Room schema 或迁移；不新增 URL 字段加密。
- Round127 UI 源码契约 10/10；完整 Android 编译、APK、真机 UI 和真实网盘平台验收未完成。
- 详见 `reports/ROUND127_YUNX_WORKSPACE_UI_20261201.md`。

## Round126：YunX 工作台接入清风原生 Compose 页面（2026-12-01）

- `pan_resolver` 现在直接在清风工具箱单 Activity + Compose Navigation 中渲染 YunX `MainScreen`，不再从中间入口启动第二个 `com.yunx.app.MainActivity`。内嵌入口使用清风全局 `ToolboxTheme`，顶栏显示“清风网盘解析”和当前工作区，提供返回清风工具箱的按钮。
- 内嵌时跳过 YunX 独立应用的首次启动介绍流程；保留原 YunX `MainActivity`、深链别名、外部链接和通知入口兼容。原解析、账号、下载、预览和设置代码继续由 `feature-yunx` 提供，没有复制出第二套业务实现。
- 未修改 YunX 下载 URL/音视频 URL 字段、Room schema/version 24、旧下载记录或迁移；不新增 URL 字段加密。清风快传、云枢、音乐与视频不在本轮改动范围。
- Round126 入口检查 17/17、Round106 集成与 XML 检查 42/42、Round107 分享识别 JVM smoke 通过；Gradle Wrapper 下载原有分发包时 DNS 失败，未进入 Android 编译，无 APK/真机 UI 验收。
- 详见 `reports/ROUND126_YUNX_QINGFENG_COMPOSE_EMBED_20261201.md`。

## Round125：云枢下载断点续传与 LocalSend 核心复核（2026-12-01）

- 云枢已知长度文件下载改为应用私有暂存：网络中断后再次下载同一设备、同一文件时，按已接收偏移发送 HTTP `Range`，严格校验 `206`、`Content-Range`、响应剩余长度与目录中的总长度；服务端忽略 Range 时会截断旧暂存并安全退回完整下载。
- 续传检查点按主机/端口、证书指纹、远端文件 ID、目录文件大小和修改时间隔离；保存服务端完整 SHA-256，不保存配对访问令牌。每次重试核对摘要一致性。完整暂存文件经长度与 SHA-256 校验后才复制到 SAF 目标，输出失败时保留已验证检查点供下次重新复制。
- 检查点最多 5 份，超过 7 天清理；未知长度文件仍使用完整下载，不支持断点续传。服务端当前每次下载/续传请求仍需完整读取共享文件计算 SHA-256，故大文件断点续传会增加重试启动等待和额外 I/O。
- LocalSend 复核：原生 Kotlin 实现覆盖 IPv4/IPv6 发现/注册、单/多文件与文件夹发送、多设备并发、接收审批、取消、进度、SHA-256、可信设备和历史；并有仅在对端声明能力且 mTLS 可信时启用的清风续传扩展。该扩展不属于 LocalSend v2.2 标准协议。聊天、网页分享、二维码网页和远程 APK 列表不属于本项目约定的文件互传核心；AAR 与 Boom 均不接入。
- Round125 续传 JVM smoke 13/13、源码契约 18/18；Round122 长度校验、Round124 SHA-256 与 Round123 LocalSend 核心契约继续通过。未完成 Android 全工程编译、双设备真机和官方 LocalSend 版本互通验收。
- 详见 `reports/ROUND125_CLOUD_LAN_RESUMABLE_DOWNLOAD_20261201.md` 与 `reports/ROUND125_VALIDATION_20261201.txt`。

## Round124：云枢下载 SHA-256 内容完整性校验（2026-12-01）

- 云枢服务端在响应下载头之前读取 SAF 文件并计算 SHA-256，通过 `X-Content-SHA256` 响应头提供完整文件摘要；未知长度文件同样计算摘要。
- 客户端对实际接收的数据流同步计算 SHA-256，并在输出流 flush、界面报告成功之前与服务端摘要进行常量时间比较。缺少摘要、摘要格式无效或内容不匹配均按下载失败处理，界面沿用 Round122 的 SAF 不完整文件清理流程。
- 这是内容级校验，不是断点续传。服务端需要在正式发送前额外顺序读取一次文件，超大文件会增加启动延迟和一次额外 I/O；当前仍未完成断点续传、IPv6 和真实双设备验收。
- SHA-256 JVM smoke 5/5；Round124 源码契约 7/7；Round122 长度 smoke 8/8 与云枢历史契约通过。尚未完成 Android 全工程编译或设备验收。
- 详见 `reports/ROUND124_CLOUD_LAN_SHA256_20261201.md`。

## Round123：清风快传切换为 LocalSend 核心协议原生实现（2026-11-30）

- 统一传输中心的「设备互传」入口不再启动不存在的 Flutter Activity，而是直接使用已有 Kotlin `LanShareService` 和原生 Compose `FileShareScreen`；云枢目录共享仍保留为独立模式。
- 保留 LocalSend v2.2 的多播发现、设备注册、文件/文件夹发送、接收审批、取消、进度与 SHA-256 校验核心流程。清风快传仅保留文件发送、接收审批、取消、进度、设备信任和传输记录；聊天、浏览器分享页面、远程 APK 列表/导出接口已从快传服务中移除。
- 删除 Flutter Add-to-app 构建脚本、AAR finalizer、MethodChannel Activity 桥接模板及其工具链构建说明；上游仅保留 `packages/core` 协议参考、Apache-2.0 许可证与来源说明，不包含上游完整 Flutter App、Dart/Rust FFI 桥接、CLI 或服务端程序，也不参与 Gradle 或 APK 构建。明确不加入 Boom。
- 已更新 `AppVersion`、应用内公告、README、变更日志与专项回归。静态协议兼容检查通过不代表已完成 LocalSend 官方应用双设备互通；仍需真机验证发现、单/多文件、文件夹、审批、取消、网络切换和大文件。
- 详见 `integrations/localsend/README.md`、`reports/ROUND123_LOCALSEND_NATIVE_CORE_20261130.md`。

## Round122：云枢下载完整性校验（2026-11-30）

- 云枢客户端校验目录记录的文件大小、HTTP Content-Length 与实际接收字节数；只接受完整 HTTP 200 下载响应，发现长度变化、响应异常或连接提前结束时按失败处理。
- 下载失败后尝试通过 SAF 删除本次创建的不完整文件；若 DocumentsProvider 不支持删除或清理失败，界面会提示目标文件可能保留不完整内容。
- Round122 源码契约 11/11、独立 Kotlin/JVM 长度判断 8/8；Round104 云枢 26/26、Round95 云枢 31/31、Round103 LocalSend 22/22。全项目质量门禁 XML 151/151、Kotlin 460 文件、重复路由 0、资源引用错误 0、警告 0。
- 本轮是传输长度校验，不是 SHA-256 内容校验；客户端断点续传、IPv6、真实双设备验收仍未完成。当时 LocalSend AAR 路线尚未构建；Round123 已取消 AAR/Flutter 接入路线。Gradle Wrapper 下载仍被原镜像 DNS 阻断，未修改镜像源。
- 详见 `reports/ROUND122_CLOUD_LAN_DOWNLOAD_INTEGRITY_20261130.md`。

## Round121：阅读器核心书源链路收尾（2026-11-30）

- 在线诊断统一走与用户打开书籍相同的 `loadBook()` 链路，单独报告书籍详情、目录和首章正文，详情报告包含书名、作者与封面解析状态。
- 章节正文请求在登录检查前先确认书源启用状态；已停用书源不再触发认证/Cookie 请求。
- 修正多书源聚合搜索的 15 秒超时提示，并区分“已有部分结果”“超时且无结果”“搜索结束但存在失败书源”，避免把超时错误显示成普通无匹配。
- Round121 专项契约 8/8；Round120 的 19 个阅读器回归入口重新执行均通过。静态回归不代表第三方书源在线验收。
- 仍未完成 Android 全工程编译、APK、真机和真实书源端到端验收；未修改 Gradle 镜像。详见 `reports/ROUND121_READER_CORE_CHAIN_HARDENING_20261130.md`。

## Round120：阅读器书源 HTTP 响应兼容（2026-11-29）

- 主书源 HTTP 与 Rhino `java.ajax` 使用统一有界响应解码，处理 BOM、HTTP charset、书源显式编码、HTML meta/XML 声明，以及 gzip/zlib deflate/raw deflate。
- 压缩输入与解压后均设置响应体上限；独立 Kotlin/JVM smoke 8/8。真实网站兼容性仍需逐个书源在线验证。
- Gradle Wrapper 下载原配置 Gradle 分发包时因域名 DNS 失败，未进入 Android 编译；无 APK、无真机验证。详见 `reports/ROUND120_READER_SOURCE_HTTP_COMPAT_20261129.md`。

## Round119：阅读器核心书籍详情与目录链路（2026-11-29）

- 搜索结果打开后统一获取书籍详情与目录；书籍详情解析名称、作者、简介、分类、字数、最新章节、更新时间、封面和目录地址；详情页与目录页相同时复用同一响应。
- 详情与目录共用 Legado AnalyzeRule 和 Reader Rhino 规则上下文；原有 `listChapters()` 入口保留为兼容委托。
- 专项契约 16/16。没有真实书源网站或真机端到端验收。详见 `reports/ROUND119_READER_CORE_BOOK_SOURCE_CHAIN_20261129.md`。

## Round118：关于、公告与启动更新检查（2026-11-22）

- 关于页把产品启动图标/产品信息放在“工具箱”栏，把已有作者头像和作者主页放在“作者”栏；补充功能、包名、最低 Android 版本、技术架构和仓库信息。
- 公告抽屉突出最新公告，历史公告可折叠，底部提供统一已读操作。
- 每次回到前台检查 GitHub latest Release；同一版本在当前进程内只弹一次，重新启动应用后仍会重新检查；只有远端版本高于本地才弹更新提示。手动检查区分网络错误和仓库版本滞后。当前公开仓库最新为 v2.2，低于本地 v2.3，需先发布更高版本 Release 才会弹窗。
- 应用版本仍为 v2.3 / versionCode 93。完整变更见 `CHANGELOG_v2.3.md` 与 `docs/release/RELEASE_NOTES_v2.3.md`。

## 项目边界

- 本仓库是清风工具箱独立代码库，不与旧版 ADB 工具箱合并。
- 音乐、阅读、视频保持各自独立的信息架构与主题；共享基础设计 token 不代表统一页面样式。
- Round106 起组合程序按根目录 GNU AGPL-3.0 许可分发（项目权利人已接受 YunX AGPL 要求）；原清风自定义限制性授权仅作为历史文件保存在 `licenses/Toolbox/`。
- 第三方组件不受自有源码协议覆盖，必须遵守各自上游许可证。详见 `THIRD_PARTY_NOTICES.md`；其中标记“待核验”的项目不得据此视为已取得再分发授权。

## 技术基线

- `minSdk = 29`，`targetSdk = 35`，`compileSdk = 36`
- Java/Kotlin JVM target 17
- Kotlin 2.4.21 + Kotlin Compose compiler plugin；Compose BOM 2026.06.01（与 AGP 8.13.2 / compileSdk 36 兼容）
- 主要结构：`AppContainer`、数据/领域/系统依赖容器、Room、SAF、WorkManager、Compose Navigation

## 构建

使用项目自带 Gradle Wrapper。签名配置从 `local.properties` 或环境变量读取；release 构建要求提供独立签名配置。不要将签名密码提交到版本库。

## 天气模块 Provider 续作（2026-11-20）

- 天气服务当前可选自动、和风天气、Open-Meteo、Visual Crossing、WeatherAPI.com 和自定义 HTTPS 服务；各服务只展示已实现的请求与解析能力。
- 和风、自定义、WeatherAPI.com Key 分开写入本机加密保管箱；后台刷新读取相同 Provider 配置。
- Visual Crossing 免 Key 入口按来源 IP 公平使用，不能视为无限量；WeatherAPI.com 免费层官方标注 100,000 次/月及 3 日预报；Open-Meteo 免费接口仅限非商业用途并要求数据署名。
- 定位授权与系统定位开关均使用显式弹窗；天气页面每次重新进入和从系统设置返回时都会重新检查，授权成功后自动定位并刷新；首次定位失败会在同一流程内重试，并回退到已选/缓存城市。
- 本轮仍未完成 MET Norway、OpenWeather、Meteosource、Tomorrow.io、NOAA/NWS 的完整接入。定位 Round4 静态回归 13/13 通过，但 Gradle 编译仍受镜像 DNS 失败影响，未完成真机授权与定位验收。详见 `reports/history/weather/WEATHER_API_ROUND3_20261120.md` 和 `reports/history/weather/WEATHER_LOCATION_ROUND4_20261120.md`。

## 最新音乐整改

- **Round84（2026-11-07）：** 音乐取链增加贯穿 API / Resolver / LX JS 动作 / HTTP / 回退链的 Trace ID，强化取消传播、异步槽清理、歌词/封面多源诊断和日志脱敏。回归与限制详见 `reports/history/ROUND84_MUSIC_PIPELINE_TRACE_REFACTOR_20261107.md`。
- **Round85（2026-11-07）：** 增加断网后经 Android `VALIDATED` 网络状态触发的安全续播、切歌/暂停时的恢复意图失效保护、LX 脚本能力矩阵、日志 Trace/关键词筛选与复制、轮转日志读取和音源失败原因统计。详见 `reports/history/ROUND85_MUSIC_RECOVERY_COMPAT_DIAGNOSTICS_20261107.md`。
- **Round86（2026-11-07）：** 新增统一 `MusicSourceScheduler`，合并歌曲级成功来源记忆、来源健康快照、临时熔断和网络并发预算；URL 探测增加 HTTP/网络失败分类；强制刷新与普通取链分离去重；播放器防止旧切源结果覆盖新歌曲，并保留切换期间最新进度与暂停状态。详见 `reports/history/ROUND86_MUSIC_SOURCE_SCHEDULER_REFACTOR_20261107.md`。

## 最新阅读器与云枢网盘接入

- **Round113（2026-11-21）：** 本地 HTML/XHTML 与 EPUB 2/3 按 OPF spine 读取章节、解析章节引用 CSS、提取包内图片并接入 Legado measured-page 分页；增加受限 HTTP/HTTPS 外链点击、相邻页选区扩展与批注编辑/JSON 导出。SAF 单文件相对资源、EPUB 内部 fragment 跳转、完整 CSS 布局和图文垂直滚动仍未完成。Android 全工程编译仍被原 Gradle 镜像 DNS 阻断。详见 `reports/ROUND113_READER_LOCAL_HTML_EPUB_20261121.md`。
- **Round112（2026-11-21）：** 远程书源 `@html` 正文保留安全 HTML，解析常见 CSS/行内样式、图片、列表、表格、Ruby、上/下标和硬换行，交给 Legado measured-page 分页；正文缓存签名升级以避开旧纯文本缓存。支持范围为常见 HTML/CSS 子集，不包括外部样式表、完整 CSS 盒模型。详见 `reports/ROUND112_READER_HTML_PAGINATION_20261121.md`。

- **Round94（2026-11-11）：** 阅读器增加按书保存的点击/横滑/纯滚动翻页模式，页锚点计算、进度恢复和书签定位增加边界保护；文件工具新增独立云枢 E32 网盘入口，支持 HTTPS 邮箱登录、云端目录管理、8 MiB 分片上传/断点续传、SHA-256 去重、E30 Range 下载队列和文件夹 ZIP 下载。云枢互联网文件传输与 LocalSend/mTLS 局域网快传保持分离。详见 `reports/ROUND94_READER_CLOUD_DRIVE_20261111.md`、`reports/ROUND94_UPDATE_NOTICE_20261111.md` 和 `docs/audits/ROUND94_CLOUD_DRIVE_E32_API_20261111.md`。
  - **Round95 变更说明：** 上述 E32 邮箱登录云盘仅为 Round94 历史版本；Round95 已将主导航云枢入口改为发起者 SAF 目录共享，旧 E32 客户端源码暂时保留但不再作为主入口。

## Round98：音乐 QuickJS 与阅读 Rhino 运行时彻底分离（2026-11-12）

- 音乐侧保持 `media/LxJsEngine` + `com.whl.quickjs` 音源执行链，未修改音乐取链业务代码。
- 阅读侧统一迁移到 Legado 已随包提供的 `RhinoScriptEngine`：搜索地址 `@js`、`AnalyzeRule` 普通脚本、嵌套 URL 规则和旧式 JS 选择器都注入阅读专属 `ReaderRhinoEngine`；纯表达式返回由直接 eval 保留。
- `ReaderBookSourceEnginePool` 按书源 ID 持有独立 Rhino 实例与 `java.put/get` 会话，同一书源操作串行，不同书源可受限并发；阅读网络桥不调用音乐网络/音源接口。
- `AnalyzeRule` 与 `AnalyzeUrl` 新增可注入的 `RuleScriptEvaluator`；自定义阅读书源链路必须显式注入，其他旧调用仍保留 Legado 默认脚本引擎兼容路径。
- 当前静态检查和 JVM Rhino smoke test 不代表 Android 编译或真机验收；Rhino 执行目前没有可证明的硬超时中断，导入书源仍应视为不可信。

## Round100：阅读书源请求选项与跨阶段会话修复（2026-11-12）

- 修正 Round99 的跨阶段会话不完整：Legado `AnalyzeRule` / `AnalyzeUrl` 的 `java.put/get` 通过 Reader 专属 evaluator 会话桥接，书源 Cookie/Cache 命名空间按 sourceId 隔离；会话增加单值和总条目上限。
- 阅读搜索地址补齐 GET/POST、body、charset、headers、常见直接请求头的安全解析，并拒绝危险/非法请求头。`webView=true` 当前只提示不支持完整浏览器环境。
- 对用户的 220 条书源 JSON 做了离线结构审计：220 项全部为 JSON 对象，98 条带请求选项对象，131 条含脚本标记（只扫描，不执行）。没有访问来源站点或执行书源脚本。
- 定向静态回归 100/100、Rhino JVM 冒烟 8/8；完整 Android 编译再次因 Wrapper 镜像 DNS 失败而未启动，没有 APK/真机验收。
- 已知限制：会话当前是书源级而非书目级；任意第三方 JS 仍没有可验证的硬超时中断。详见 `reports/history/root-legacy/Round100_Σ┐«σñìµèÑσæè.md`、`reports/history/root-legacy/Round100_µ¢┤µû░σà¼σæè.md` 和 `reports/history/root-legacy/Round100_220Σ╣ªµ║Éτª╗τ║┐τ╗ôµ₧äσ«íΦ«í.md`。

## Round101：阅读书目会话隔离与局域网续传强化（2026-11-13）

- 阅读模块继续独立使用 Rhino，音乐仍独立使用 QuickJS；没有把音乐取链迁移到阅读，也没有让阅读调用音乐接口。阅读 `java.put/get` 变量按“书源 + 规范化书籍 URL”建立书目会话，搜索结果先进入临时行会话，识别 bookUrl 后迁移到正式书目会话；Cookie/Cache 命名空间仍按书源隔离，最多缓存 8 个书目会话。搜索、发现页和目录的单条异常项目会单独跳过，协程取消正常向上传播。
- 局域网断点续传新增受控 IP 漫游：同一 mTLS 证书 + 原续传 token 证明身份后才允许更新会话来源 IP；文件规格仍需一致。修复旧 IP 分块请求在并发等待锁期间通过过期授权检查的竞态，chunk、commit、进度授权均在锁内核验当前 token/证书/IP。
- 文件工具页补回独立“云枢网盘”入口，与“云枢局域网共享”和“清风快传”并列，互联网云盘、局域网只读共享、LocalSend 设备传输仍然分层。
- 验证：19 组静态回归脚本合计 334/334；Round101 专项 25/25（已计入上述合计）；Reader Rhino 使用实际 Rhino JAR 完成 Kotlin 独立编译及 JVM 冒烟 14/14；质量门禁 151/151 XML、398 个 Kotlin 文件、0 错误/0 警告。Gradle Wrapper 因镜像 DNS 失败、在构建启动前退出；未生成 APK，未完成真机或双设备验收。
- 详见 `reports/history/root-legacy/Round101_Σ┐«σñìµèÑσæè.md`、`reports/history/root-legacy/Round101_µ¢┤µû░σà¼σæè.md`、`reports/history/root-legacy/Round101_Θ¬îΦ»üΦ«░σ╜ò.txt`。

## Round102：阅读字符集兼容与断点续传恢复加固（2026-11-13）

- 阅读 Rhino 规则前缀和闭合标签改为大小写不敏感，兼容 `@JS:` / `<JS>` 等书源变体；`java.ajax` 按 BOM、HTTP charset、HTML meta charset 解码，改善 GBK/GB18030 页面乱码，并保留 GET-only、目标地址校验和 4 MiB 响应限制。
- 阅读分页映射补强最终滚动锚点。ReaderHub 与 ReaderScreen 继续共享 AppContainer 中的 Reader Rhino 引擎池。
- 清风 mTLS 断点续传修复取消与 prepare 的 entry 注册表竞态；旧 token 对应 checkpoint 已失效时返回 410，发送端清除本地旧续传身份并以新 transfer ID 自动重启一次。接收端存储 I/O 失败返回可重试 5xx。
- 音乐取链没有修改：音乐继续 QuickJS，阅读继续 Rhino，业务规则、网络桥和会话各自独立。
- 验证：70/70 Python 回归脚本、Cloud LAN 专项 29/29、Round102 定向 15/15、Reader Rhino JVM 冒烟 18/18、Android XML 152/152。Android Gradle 编译仍因 Wrapper 镜像 DNS 失败而未启动；无 APK、无真机/双设备验收。
- 详见 `reports/history/root-legacy/Round102_Σ┐«σñìµèÑσæè.md`、`reports/history/root-legacy/Round102_µ¢┤µû░σà¼σæè.md`、`reports/history/root-legacy/Round102_Θ¬îΦ»üΦ«░σ╜ò.txt` 和 `reports/history/root-legacy/Round102_Gradleτ╝ûΦ»æτè╢µÇü.txt`。

## Round105：独立网盘解析入口（2026-11-20）

- 以 Round104 为唯一源码基线，新增独立 `pan_resolver` 页面、路由和文件工具/工具中心入口；原 `CLOUD_DRIVE = CLOUD_LAN_SHARE` 兼容别名未改动。
- 历史阶段：页面通过外部 YunX 深链交接链接；该方案已被 Round106 完整源码模块集成取代，不代表当前版本仍需单独安装 YunX。
- Round105 定向静态检查 16/16、纯 Kotlin JVM 链接识别/深链 smoke test 通过、Manifest XML 解析通过。完整 Android 编译因 Gradle Wrapper 所用镜像 `mirrors.cloud.tencent.com` DNS 失败而未能启动；未生成 APK、未进行设备验证。见 `reports/ROUND105_PAN_RESOLVER_YUNX_INTEGRATION_20261120.md`。


## Round106：YunX 完整功能模块接入（2026-11-20）

- 用户接受 YunX AGPL-3.0，基于其 1.3.1 源码将完整解析器作为 `feature-yunx` Android Library 接入同一 APK，不再依赖额外安装 YunX 应用。
- 保留 YunX 自己的解析/账号/下载/预览/设置页面与 `yunx.db` / `yunx_settings` 数据域。网盘解析和媒体解析使用 YunX 独立功能工作台；清风快传（LocalSend）与云枢局域网共享仍然是两个独立传输模式，不共享业务状态。
- 功能覆盖以上游源码实际实现为准：10 类网盘、7 类媒体平台、账号登录、多账号管理、目录解析、链接/口令识别、媒体与图集解析、在线预览、批量下载、断点续传、下载队列、收藏、临时转存清理、认证备份/恢复、代理和诊断设置。
- 移除依赖 `com.yunx.app` 独立 applicationId 的反篡改终止逻辑；应用初始化改为由 `ToolboxApp` 调用 `YunXRuntime`；修复外部链接 Activity-alias 与 host applicationId 不同造成的启停问题。
- 凭证存储升级为 Android Keystore AES-GCM，覆盖网盘/媒体 Cookie、JWT、GitHub Token 与持久化下载请求头；成功读到历史明文/v1 密文后迁移到 v2，不可解密时保留原值。Gopeed 原生 kernel `.so` 不在上游源码归档中；下载引擎页提供按设备 ABI 从上游发布资源/网盘来源下载并校验导入的流程，也可导入兼容 AAR。只有内核导入成功后才能选择 Gopeed。
- 内嵌 YunX 的独立 APK 更新器已关闭，避免误下载上游独立包覆盖/替换宿主；关于页、引导页显示 YunX 上游组件版本。Gopeed 预发布开关只作用于 Gopeed 内核 Release 通道。
- 对平台接口明确标记为成人/受限分级的媒体作品，在创建媒体下载直链前停止解析。
- 当前阶段为源码集成候选：Android Gradle 完整编译、APK 安装、Keystore 仪器测试、各网盘账号真实认证、媒体平台真实解析和下载续传真机测试尚未完成。请勿把源码接入等同于端到端验收。

## 已知限制

- 本源码审议/整改批次尚未完成 Android Gradle 编译、APK 构建和真机验收；静态检查不能代替这些验证。
- 阅读书源 JS 由用户导入，仍应视为不可信代码。阅读网络桥已增加目标地址/重定向/响应体限制，但 Rhino 同步脚本执行目前没有可证明的硬超时中断。
- 音乐 QuickJS wrapper/native 二进制及部分本地 JAR 的来源、许可证或再分发证明仍待核验。不得将当前工程描述为“第三方授权全部闭环”。
- 局域网快传分为 HTTP 兼容入口与证书指纹固定的 mTLS 设备传输入口；清风断点续传扩展仅在可信 HTTPS/mTLS 对端能力协商成功后启用。标准 LocalSend v2.2 端点保持不变，浏览器 HTTP 兼容入口不加密。详见 `SECURITY.md` 及 `docs/design/` 下的 QF Resume V1 协议设计和实现历史文档。

## 文档索引

- `docs/AI_DEVELOPMENT_MASTER_GUIDE.md`：全项目架构、边界、模块地图与开发规范
- `docs/AI_HANDOFF_ROUND133.md`：最新一轮 AI 接手文档
- `ARCHITECTURE.md`：模块边界与数据流
- `PRIVACY.md`：数据处理、联网与权限说明
- `SECURITY.md`：威胁模型、已知限制与修复边界
- `THIRD_PARTY_NOTICES.md`：第三方依赖与本地二进制台账
- `docs/COMPATIBILITY.md`：Android 版本与设备验证矩阵
- `docs/RELEASE_CHECKLIST.md`：发布前检查清单
- `reports/ROUND302_R73_CANDIDATE_LIST_20261223.md`：R73 开源移植候选清单索引（ImageToolbox 1–12 + 开源清单 13–32，含来源路径与落地状态；R74 已更新 #4/#8/#14）
- `reports/ROUND304_R74_OPEN_SOURCE_PORT_20261223.md`：R74 模板拼图 / 图片数字水印 / 音频响度计落地与验证报告
- `reports/ROUND305_R75_OPEN_SOURCE_PORT_20261223.md`：R75 离线词典 / 汉字笔顺 / 编码配方 / 局域网发现 + backdrop/Miuix/XXPermissions/Flinger/Markdown 落地与验证报告
- `reports/ROUND306_R76_OPEN_SOURCE_PORT_20261223.md`：R76 A 组 YAML / HTTP 文件服务器 / UPnP 端口映射 + DNS / 计算器 / 单位换算落地与静态核对报告（未编译）
- `reports/ROUND307_R77_OPEN_SOURCE_PORT_20261224.md`：R77 剩余 B/C/D/E 组 SMB / SSH-SFTP / POI / Calendar+Reorderable / Vico / lyrics / LuaJ / Telephoto 落地与静态核对报告（未编译）

- **Round87（2026-11-07）：** 播放队列新增清空并停止确认；文件快传新增 SAF 文件夹/目录结构、修改时间元数据、Wi-Fi Network 路由选择与热点复用、多设备发送、局域网文本消息、远端启动器应用列表及 APK 下载。速度和时间戳仍需真机验证；LAN 仍为 HTTP 明文。详见 `reports/history/ROUND87_MUSIC_QUEUE_LAN_TRANSFER_20261107.md`。
- **Round88（2026-11-07）：** 对照用户提供的 LocalSend 源码修正发现协议版本为 v2.2，扩展多 Wi-Fi / Ethernet 接口组播、接口动态刷新和发现服务重启保护；记录对端 HTTP / HTTPS 类型，并阻止未实现 mTLS 的 HTTPS 节点被明文降级。LocalSend 源码包许可证核对为 Apache-2.0。本轮未复制 LocalSend 应用源码；当前仍未实现 HTTPS/mTLS、IPv6 发现及真机网络验收。详见 `docs/audits/LAN_SHARE_LOCAL_SEND_V2_2_AUDIT_20261107.md`。


## 最新局域网快传整改

- **Round89–90（2026-11-07）：** 增加独立 mTLS 传输入口、客户端证书校验与证书指纹信任管理；HTTP 兼容监听与 mTLS 监听分离。
- **Round91–92（2026-11-08）：** 修复小文件二进制流预读、上传会话并发安全、活动 Socket 取消、传输 Trace ID 与源文件完整性核验。
- **Round93（2026-11-08）：** 新增清风可选断点续传 V1：HTTPS/mTLS 能力协商、4 MiB 有序分块、fsync 后 checkpoint、服务端权威偏移恢复、SHA-256 提交、无覆盖文件发布、token 请求头传递和过期清理。后续全链路复审又修复人工审批超时、Socket 注册/取消/服务停止竞态、提交后取消状态不一致、分块中途断开误判致命错误，以及稳定 transfer ID 租约未刷新的问题。LocalSend v2.2 标准上传端点保持不变。相关静态回归 180/180、存储层隔离行为测试 18/18；完整 Android 编译和双设备互传仍未验收。详见 `reports/ROUND93_FULL_CHAIN_AUDIT_20261108.md` 与 `reports/ROUND93_UPDATE_NOTICE_20261108.md`。

## Round95：云枢局域网共享与 LocalSend 上游嵌入准备（2026-11-12）

- 云枢主入口已改为“发起者共享手机目录”：SAF 选择共享根目录、二维码/临时访问码、同一局域网浏览、分类/搜索、图片/视频/PDF 预览、Range 下载；远端只读，不提供上传或删除接口。
- Round104 已将云枢目录共享恢复为原生应用间协议：私有 Wi-Fi/以太网 IPv4 监听、HTTPS/mTLS、SHA-256 证书固定与临时访问令牌；仅开放只读目录列表和下载 API，不返回网页页面。停止共享关闭 Socket 并撤销临时 token，保留 SAF 目录授权。
- Round94 E32 邮箱登录云端入口已从主导航下线；旧云端客户端源码保留用于历史迁移审计，未删除旧云端数据，也未宣称已自动迁移。
- 清风快传已纳入 LocalSend `1.18.2+64` 完整源码、Rust core、Android MethodChannel 桥接模板与 Flutter add-to-app 脚本。Round103 后不再静默回退旧 Kotlin 传输引擎；AAR 未构建时会显示不可用状态，双向 LocalSend 互操作尚未验收。
- 验证：云枢/集成静态断言 29/29，并通过 LocalSend finalizer 模拟 POM 合并/幂等性测试；AndroidManifest XML 解析通过；浏览器端 JavaScript `node --check` 通过；新增 Kotlin 文件解析扫描未发现语法诊断。`./gradlew :app:compileDebugKotlin` 未能启动，Gradle 8.11.1 Wrapper 下载因配置的 Tencent 镜像域名 DNS 失败而中止；未构建 APK、未进行真机/双设备测试。
- 详细记录：`reports/ROUND95_CLOUD_LAN_SHARE_LOCALSEND_INTEGRATION_20261112.md`、`reports/ROUND95_UPDATE_NOTICE_20261112.md`、`reports/ROUND95_VALIDATION_LOG_20261112.txt`。


## 局域网传输中心统一（Round103 历史版本，已由 Round104 扩展）

- `清风快传` 与历史 `云枢局域网共享` 入口现在统一打开原生「局域网传输中心」。旧 `cloud_lan_share` 路由仅作为兼容地址，指向同一页面。
- Round103 当时仅展示 LocalSend 主动设备互传；Round104 新增并恢复云枢目录共享模式，二者现共用一个入口但保持协议隔离。
- Round103 时旧云枢网页目录共享曾停止；Round104 已将其重构为原生应用间 HTTPS/mTLS 目录 API。LocalSend 的网页分享按钮仍从嵌入 UI 隐藏。
- 当前环境没有 Flutter/Dart/Rust 工具链，Flutter AAR 尚未构建。新 UI 会明确显示集成状态，不会悄悄回退到旧 Kotlin 传输代码。见 `integrations/localsend/README.md` 和 `reports/ROUND103_UNIFIED_LOCALSEND_TRANSFER_CENTER_20261120.md`。


## 局域网传输中心双模式与云枢原生客户端（Round104，2026-11-20）

- 同一个「局域网传输中心」提供「设备互传 · LocalSend」和「云枢目录共享」两种模式。前者负责主动发送/接收；后者负责本机目录常驻共享与另一台清风工具箱内的目录浏览/下载。
- 云枢服务改为 HTTPS/mTLS，只提供只读 JSON 目录 API 和文件下载，不再返回网页 HTML；配对包含临时访问码与主机证书 SHA-256 指纹。
- 停止共享撤销会话 token 并关闭服务，但保留用户选择的 SAF 目录授权。客户端内置二维码扫描和系统保存文件选择器，不跳转浏览器。
- 继续增加服务启动中/取消状态，降低重复启动风险；系统保存文件前清理远端建议文件名中的危险字符。云枢目前限 IPv4，客户端断点续传 UI 尚未实现。
- 验证：Round104 专项 26/26、云枢 31/31、统一入口 22/22、阅读/云端路由回归 32/32；Round101/102 与 LocalSend readiness 也通过。新增客户端 Kotlin 文件通过轻量接口桩编译；完整 Gradle 编译仍受既有镜像 DNS 阻断，未构建 APK，未完成真机/双设备验收。LocalSend Flutter AAR 仍未构建。详见 `reports/ROUND104_CLOUD_SHARE_NATIVE_CLIENT_20261120.md`。


## Round131：文件管理器目录统计与 ZIP 创建安全增强（2026-12-02）
- SAF 目录属性统计限制为最多 10,000 个条目、128 层深度和 2 GB 累计数据；遍历支持协程取消并检测重复目录引用。
- ZIP 创建限制为最多 10,000 个条目、128 层深度和 2 GB 实际读取数据；保留私有临时归档、完整成功后才写入 SAF 目标的流程。
- 属性统计超限或 Provider 读取失败时显示具体错误并恢复界面状态。没有运行 Gradle 编译或 APK 构建，按项目约定由用户本地编译。
