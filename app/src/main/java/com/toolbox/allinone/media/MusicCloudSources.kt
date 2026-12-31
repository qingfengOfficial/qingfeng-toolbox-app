package com.toolbox.allinone.media

import android.content.Context
import android.util.LruCache
import com.toolbox.allinone.update.AccelRoute
import com.toolbox.allinone.update.GithubAccel
import com.toolbox.allinone.update.GithubAccelProbeCancelledException
import com.toolbox.allinone.update.GithubAccelProbeHub
import kotlinx.coroutines.ensureActive
import org.json.JSONObject
import java.security.MessageDigest

/**
 * R109：音源改为「云端清单 + 实时下载」，脚本不再随包内置。
 *
 * 设计要点：
 * - 清单本身也放在云端（[CATALOG_URLS]），改 JSON 就能增删/换音源，不用发版；
 *   云端清单取不到时用代码里的 [FALLBACK] 兜底，保证离线/被墙也能用。
 * - 脚本下载统一走 [GithubAccel]（与软件更新同一套加速层）：并发探活所有前缀线路，按最快优先下载，
 *   失败继续往后，最后回退 GitHub 官方直连；内容和仓库保持同步，因此拿到的就是最新脚本。
 * - 下载后走与手动导入完全相同的路径：解析元信息 → 写进 LX 源列表 → QuickJS 执行。
 * - 不缓存成 assets，不注入任何平台 Cookie / 会员凭据。
 * - R111：清单可带 `sha256`，下载后先比对再落盘——清单被改或被中间人换脚本都会在安装前拦下；
 *   版本号相同的脚本被上游悄悄改内容，也会以「校验失败」暴露而不是静默装进去。
 */
data class MusicCloudSource(
    val id: String,
    val displayName: String,
    val version: String,
    val author: String,
    val license: String,
    val platforms: String,
    val note: String,
    val urls: List<String>,
    val recommended: Boolean = false,
    /** 脚本全文 SHA-256（小写十六进制）。为空表示清单未提供，仅做格式校验。 */
    val sha256: String? = null,
    /**
     * R121：收录日期 `YYYY-MM-DD`，清单里手工维护。
     *
     * 用途只有一个——把列表**按日期倒序**排，让用户先看到「最近收录的」，而不是按 JSON 里谁先写谁在前。
     * 空字符串表示清单没标日期，排序时一律沉到末尾（保持清单原顺序），不猜、不按版本号假装。
     */
    val added: String = "",
    /**
     * R121：风险标注（可选）。清单作者写「混淆加密不可审计」「许可未声明」这类话时原样显示，
     * 让用户在自选时看得见代价；为空表示没有需要额外提示的已知问题。
     */
    val risk: String = "",
)

/**
 * 与用户的 LX 源列表对比得到的安装状态。
 *
 * [LOCAL_NEWER]（R114）：本机装的版本比清单里的还高——清单滞后于脚本仓库，或被手动装了清单外的新版。
 * 这种情况默认**不允许**再点一下就把本机降回去，否则「点卡片」等于偷偷降级。
 */
enum class MusicCloudState {
    NOT_INSTALLED,
    INSTALLED,
    OUTDATED,
    LOCAL_NEWER,

    /**
     * R120：版本号相同但**内容不同**。
     *
     * 云端音源作者经常原地改脚本、不升版本号（甚至版本号是写死在脚本头里的），
     * 按版本号比较会让人永远停在旧内容。所以只要清单声明的 sha256 与本机脚本的实际 sha256 不同，
     * 就算「需要更新」——版本号只用来区分「有新版」还是「同版本被换内容」。
     */
    CONTENT_CHANGED,
}

/** R120：无论「版本更高」还是「同版本内容变了」，都算需要（重新）获取。 */
fun needsUpdate(state: MusicCloudState): Boolean =
    state == MusicCloudState.OUTDATED || state == MusicCloudState.CONTENT_CHANGED

/**
 * 一次清单读取结果；[fromRemote] 为 false 表示用了兜底清单。
 *
 * R114 补充可观测字段：命中的是**哪条线路**（[origin]）、清单自己声明的版本时间（[updated]）、
 * 这次读取的时刻（[fetchedAt]）与是否强制刷新（[forced]）——排查「改了清单但应用看不到」时，
 * 只凭「成功/失败」无法区分「拿的是缓存」还是「真的没有新内容」。
 */
data class MusicCloudCatalog(
    val sources: List<MusicCloudSource>,
    val fromRemote: Boolean,
    val message: String? = null,
    val origin: String = "",
    val updated: String = "",
    val fetchedAt: Long = 0L,
    val forced: Boolean = false,
    /** R115：远端清单的验签结果；兜底清单为 [MusicCloudSignature.Result.SIGNED]（代码内置，等同于可信）。 */
    val signature: MusicCloudSignature.Result = MusicCloudSignature.Result.SIGNED,
    /** 验签失败时的逐线路原因，用于面板提示「为什么用的是兜底」。 */
    val signatureNote: String = "",
)

object MusicCloudSources {

    private const val ID_PREFIX = "lx_cloud_"

    /**
     * 云端清单：改这份 JSON 就能增删音源，不用发版。
     * 清单仓库与安装包仓库分开（qingfeng-music-sources），避免音源条目和 release 资产互相挤占；
     * 旧路径（qingfeng-kit）保留在最后，仓库搬迁时不会立刻断供。
     */
    val CATALOG_URLS: List<String> = listOf(
        "https://raw.githubusercontent.com/qingfengOfficial/qingfeng-music-sources/main/music-sources.json",
        "https://cdn.jsdelivr.net/gh/qingfengOfficial/qingfeng-music-sources@main/music-sources.json",
        "https://raw.githubusercontent.com/qingfengOfficial/qingfeng-kit/main/music-sources.json",
    )

    /**
     * R114：jsDelivr 清缓存入口。
     *
     * raw 走 CDN，改完仓库后实测会持续十几分钟返回旧内容，且没有可用的清缓存接口；
     * jsDelivr 相反，可以先 POST/GET 一次 purge 再取，实测 200 + 立即拿到新版（1.5s 左右）。
     * 所以「强制刷新」= 先 purge jsDelivr，再按 jsDelivr 优先顺序取清单。
     *
     * 曾考虑 GitHub Contents API，实测两点不通：本项目 fetchUrlText 的 Accept 头会被 API 判 415；
     * 未认证限额 60 次/小时按 IP 计，共享出口很容易整天 403。两处合计使它在真机上不可依赖。
     */
    const val PURGE_URL: String =
        "https://purge.jsdelivr.net/gh/qingfengOfficial/qingfeng-music-sources@main/music-sources.json"

    private const val PREFS = "music_sources_v2"
    private const val KEY_CATALOG_UPDATED = "catalog_updated"
    private const val KEY_CATALOG_SHA = "catalog_sha256"
    private const val KEY_CATALOG_FORCE_AT = "catalog_force_at"

    /**
     * 兜底清单（只在代码里记 URL，不含脚本字节）；与云端清单保持同一条目顺序。
     * 2026-12-28 起 9 个用户提供音源托管在 qingfeng-music-sources/sources/，应用只按 URL 运行时下载。
     */
    val FALLBACK: List<MusicCloudSource> = listOf(
        MusicCloudSource(
            id = "${ID_PREFIX}" + "stellarwave",
            displayName = "星澜聚合音源",
            version = "4.0.2", author = "星澜团队", license = "MIT",
            platforms = "QQ / 网易云 / 酷我 / 酷狗 / 咪咕 / 汽水",
            note = "星澜 v4.0.2 与墨澜 2.3.6 融合版；QQ 走落月主线路，含母带 / 全景声 / 汽水。后端可用性随时间变化。",
            urls = listOf(
                "https://raw.githubusercontent.com/qingfengOfficial/qingfeng-music-sources/main/sources/stellarwave-v4.0.2.js",
                "https://cdn.jsdelivr.net/gh/qingfengOfficial/qingfeng-music-sources@main/sources/stellarwave-v4.0.2.js",
            ),
            recommended = true,
            sha256 = "d186346cec8f813dc447bebcc4d5a29a5ad41f62c90102edb196d67cc870eaf2",
            added = "2026-12-26",
        ),
        MusicCloudSource(
            id = "${ID_PREFIX}" + "molan_241",
            displayName = "墨澜聚合音源",
            version = "2.4.1", author = "白姬9527", license = "MIT",
            platforms = "QQ / 网易云 / 酷我 / 酷狗 / 咪咕 / 汽水",
            note = "全平台支持 FLAC，QQ/网易云/酷我/酷狗/咪咕支持母带，新增汽水音乐；2026-12-02 修复网易云。",
            urls = listOf(
                "https://raw.githubusercontent.com/qingfengOfficial/qingfeng-music-sources/main/sources/molan-v2.4.1.js",
                "https://cdn.jsdelivr.net/gh/qingfengOfficial/qingfeng-music-sources@main/sources/molan-v2.4.1.js",
            ),
            recommended = true,
            sha256 = "b96f42afb57bf53af332d1777d07c0eca1fa7f800ab4de25abc1024e58458a4a",
            added = "2026-12-26",
            risk = "脚本经混淆保护，无法逐行审计；应用仅从本仓库清单获取并核对 sha256。",
        ),
        MusicCloudSource(
            id = "${ID_PREFIX}" + "qixian",
            displayName = "栖弦Dev1.1.2蛊",
            version = "1.1.2", author = "未署名", license = "未声明",
            platforms = "全平台多源",
            note = "作者标注「橘子·最后更新 2026-11-19」；全平台多源，内置多组接口凭据。",
            urls = listOf(
                "https://raw.githubusercontent.com/qingfengOfficial/qingfeng-music-sources/main/sources/qixian-dev-1.1.2.js",
                "https://cdn.jsdelivr.net/gh/qingfengOfficial/qingfeng-music-sources@main/sources/qixian-dev-1.1.2.js",
            ),
            recommended = true,
            sha256 = "42c54cfcee9519e5057bb08b9d56855b977d343f29c6867b1421c516e4922004",
            added = "2026-12-26",
            risk = "许可未声明，含硬编码接口凭据；接口可能随时失效。",
        ),
        MusicCloudSource(
            id = "${ID_PREFIX}" + "universe",
            displayName = "宇宙音源",
            version = "1.0.3", author = "Toskysun", license = "未声明",
            platforms = "QQ / 网易云 / 酷我 / 酷狗 / 咪咕 / 汽水",
            note = "支持五大平台与汽水音乐；作者自述为聚合多源。",
            urls = listOf(
                "https://raw.githubusercontent.com/qingfengOfficial/qingfeng-music-sources/main/sources/universe-v1.0.3.js",
                "https://cdn.jsdelivr.net/gh/qingfengOfficial/qingfeng-music-sources@main/sources/universe-v1.0.3.js",
            ),
            recommended = false,
            sha256 = "c70be899dd537e2865d499dc907a6344cbed3ec48dce35f172eeaf205f1f6c71",
            added = "2026-12-26",
            risk = "许可未声明。",
        ),
        MusicCloudSource(
            id = "${ID_PREFIX}" + "yuxi_final",
            displayName = "屿溪-终章",
            version = "0.0.0", author = "屿溪", license = "未声明",
            platforms = "四平台母带 + 咪咕 24bit",
            note = "公益音源；作者注明支持四平台母带与咪咕 24bit，咪咕接口来自星海音乐源。",
            urls = listOf(
                "https://raw.githubusercontent.com/qingfengOfficial/qingfeng-music-sources/main/sources/yuxi-final.js",
                "https://cdn.jsdelivr.net/gh/qingfengOfficial/qingfeng-music-sources@main/sources/yuxi-final.js",
            ),
            recommended = false,
            sha256 = "b45e05b8c043f0e715f9856ea400707bdf131b9c05b5014e1de9d0821a9972a7",
            added = "2026-12-26",
            risk = "许可未声明；代码经混淆，且作者注明接口为私下分享。",
        ),
        MusicCloudSource(
            id = "${ID_PREFIX}" + "hyw_beta",
            displayName = "HYWmusic_beta_公益测试",
            version = "0.74.0", author = "Ryn", license = "MIT",
            platforms = "酷我 / 酷狗 / QQ / 网易云 / 咪咕",
            note = "公益测试版；支持 128k/320k/flac/母带/全景声等音质档位，依赖作者后端。",
            urls = listOf(
                "https://raw.githubusercontent.com/qingfengOfficial/qingfeng-music-sources/main/sources/hywmusic-beta-0.74.0.js",
                "https://cdn.jsdelivr.net/gh/qingfengOfficial/qingfeng-music-sources@main/sources/hywmusic-beta-0.74.0.js",
            ),
            recommended = false,
            sha256 = "cc5150108b833a2e1d92a0d43cca7667e571055043c51bcfca1348cca610c681",
            added = "2026-12-26",
            risk = "依赖第三方后端与更新地址，稳定性不保证。",
        ),
        MusicCloudSource(
            id = "${ID_PREFIX}" + "kxh",
            displayName = "K×H测试",
            version = "1.7.17", author = "HYW & Koneko", license = "版权未声明",
            platforms = "QQ / 网易云 / 酷我 / 酷狗 / 咪咕",
            note = "多源聚合 + 多链路回退，支持 5 大平台，部分接口带加密保护（保留版权头）。",
            urls = listOf(
                "https://raw.githubusercontent.com/qingfengOfficial/qingfeng-music-sources/main/sources/kxh-test-1.7.17.js",
                "https://cdn.jsdelivr.net/gh/qingfengOfficial/qingfeng-music-sources@main/sources/kxh-test-1.7.17.js",
            ),
            recommended = false,
            sha256 = "5c0fd239110e4835533d7f289ad895cae2ded3917af501db0650f08f592265ea",
            added = "2026-12-26",
            risk = "保留版权头、未声明开源许可；代码混淆且含第三方接口凭据，仅作测试，不推荐长期启用。",
        ),
        MusicCloudSource(
            id = "${ID_PREFIX}" + "changqing",
            displayName = "长青SVIP音源（二改修复版）",
            version = "1.2.0", author = "未署名", license = "未声明",
            platforms = "未声明",
            note = "二改修复版；带远端更新地址。",
            urls = listOf(
                "https://raw.githubusercontent.com/qingfengOfficial/qingfeng-music-sources/main/sources/changqing-svip-1.2.0.js",
                "https://cdn.jsdelivr.net/gh/qingfengOfficial/qingfeng-music-sources@main/sources/changqing-svip-1.2.0.js",
            ),
            recommended = false,
            sha256 = "48d5fed8b46344e9298d55427382ce573485a264a2ae287ed829e2f2548223e8",
            added = "2026-12-26",
            risk = "许可与支持平台未声明，代码经混淆，依赖外部更新地址；仅作测试。",
        ),
        MusicCloudSource(
            id = "${ID_PREFIX}" + "luoxue_vip",
            displayName = "洛雪独家音源 V9",
            version = "9", author = "w", license = "未声明",
            platforms = "未声明",
            note = "作者标注后续更新关注公众号；启动时读取服务端下发配置（保留版权头）。",
            urls = listOf(
                "https://raw.githubusercontent.com/qingfengOfficial/qingfeng-music-sources/main/sources/luoxue-vip-v9.js",
                "https://cdn.jsdelivr.net/gh/qingfengOfficial/qingfeng-music-sources@main/sources/luoxue-vip-v9.js",
            ),
            recommended = false,
            sha256 = "b20e5d4edaa6f3d3598aca724e179043b40ce287605c8f22f6056061b9ddd266",
            added = "2026-12-26",
            risk = "保留版权头、未声明开源许可；代码混淆并依赖作者服务端配置，服务可用性不保证。",
        ),
        MusicCloudSource(
            id = "${ID_PREFIX}" + "molan",
            displayName = "墨澜聚合音源（上游 2.4.0）",
            version = "2.4.0", author = "白姬9527", license = "MIT",
            platforms = "QQ / 网易云 / 酷我 / 酷狗 / 咪咕 / 汽水 / JOOX",
            note = "上游仓库 2.4.0 发布版，保留作兜底；QQ 走 QMCv2（返回加密串，需运行时兼容）。",
            urls = listOf(
                "https://raw.githubusercontent.com/baiji6/molanyinyueyuan/main/墨澜音乐源v2.4.0.js",
                "https://cdn.jsdelivr.net/gh/baiji6/molanyinyueyuan@main/墨澜音乐源v2.4.0.js",
            ),
            recommended = false,
            sha256 = "0caf26e8d20b6546c0487c7f69701926b52140f3c0be5138580d7ceddfc8cc2e",
            added = "2026-12-26",
        ),
        MusicCloudSource(
            id = "${ID_PREFIX}" + "molan_old",
            displayName = "墨澜聚合音源（旧版兜底）",
            version = "2.3.0", author = "白姬9527", license = "MIT",
            platforms = "QQ / 网易云 / 酷我 / 酷狗 / 咪咕",
            note = "后端条目最全的老版本；新版 QQ 取不到时留作兜底。",
            urls = listOf(
                "https://raw.githubusercontent.com/baiji6/molanyinyueyuan/main/墨澜音乐源v2.3.0.js",
                "https://cdn.jsdelivr.net/gh/baiji6/molanyinyueyuan@main/墨澜音乐源v2.3.0.js",
            ),
            recommended = false,
            sha256 = "9667af5501684e6948d8a24d20269cc90af6aa0fc196f2e6b8534f82ef053dd2",
            added = "2026-12-26",
        ),
    )

    fun isCloud(sourceId: String): Boolean = sourceId.startsWith(ID_PREFIX)

    /** 按 id 在代码内置兜底清单里找同一条；云端新增条目没有内置版本，返回 null（不能回滚）。 */
    fun fallbackOf(sourceId: String): MusicCloudSource? =
        FALLBACK.firstOrNull { it.id == sourceId }

    fun installedOf(sources: List<LxJsSource>, cloud: MusicCloudSource): LxJsSource? =
        sources.firstOrNull { it.id == cloud.id }

    /**
     * R120：**内容哈希优先于版本号**。
     *
     * 判断顺序：
     * 1. 没装 → 未获取；
     * 2. 清单带 sha256 且本机有脚本文本 → 比哈希：相同即「已一致」，不同再看版本号
     *    （清单更高 = OUTDATED 有新版；本机更高 = LOCAL_NEWER 防降级优先；同版本 = CONTENT_CHANGED 内容被换）；
     * 3. 清单没带 sha256（旧清单/兜底条目）→ 退回版本号比较，[contentVerified] 为 false 由 UI 说明。
     *
     * 为什么不纯用版本号：作者常原地改脚本不升版本号，按版本号比会永远显示「已一致」，用户拿不到新内容。
     */
    fun stateOf(sources: List<LxJsSource>, cloud: MusicCloudSource): MusicCloudState {
        val installed = installedOf(sources, cloud) ?: return MusicCloudState.NOT_INSTALLED
        val cloudSha = cloud.sha256?.trim()?.lowercase()?.takeIf { it.isNotBlank() }
        val localSha = contentSha(installed)
        if (cloudSha != null && localSha != null) {
            if (localSha == cloudSha) return MusicCloudState.INSTALLED
            // 哈希不同时仍要看版本高低：本机版本更高说明清单滞后，防降级优先于「按内容更新」，
            // 否则这里会变成一条绕过 R114 保护、把可用脚本静默换成旧内容的通道。
            val cmp = compareVersion(installed.version, cloud.version)
            return when {
                cmp < 0 -> MusicCloudState.OUTDATED
                cmp > 0 -> MusicCloudState.LOCAL_NEWER
                else -> MusicCloudState.CONTENT_CHANGED
            }
        }
        return when {
            compareVersion(installed.version, cloud.version) < 0 -> MusicCloudState.OUTDATED
            compareVersion(installed.version, cloud.version) > 0 -> MusicCloudState.LOCAL_NEWER
            else -> MusicCloudState.INSTALLED
        }
    }

    /**
     * R122：内容哈希**记忆化**。
     *
     * 为什么要：`stateOf` 与 `statusLabel` 在列表每次重组时都会对同一条脚本求哈希（一条 74–127KB），
     * 十几条源时每次重组就是几 MB 的 SHA-256——R120 留下的掉帧隐患。
     *
     * 键用**脚本文本本身**，不用 `(id, length)`：作者原地改一两个字而长度不变时，`(id, length)` 会命中旧哈希，
     * 正好把 R120 要发现的那类变更吃掉——不能拿正确性换性能。String 不可变，`equals` 同实例先比引用、
     * `hashCode` 首次算出后缓存在 String 对象里，所以命中是 O(1)；键存的就是原字符串引用，不复制内容。
     * 容量 16 条（脚本对象本来就在内存里，被挤出去的重新算一次即可）。
     */
    private const val CONTENT_SHA_MEMO_ENTRIES = 16
    private val contentShaMemo = LruCache<String, String>(CONTENT_SHA_MEMO_ENTRIES)

    /** 本机脚本实际内容哈希；指定文件模式（fileUri）没有文本缓存时返回 null，只能退回版本号比较。 */
    fun contentSha(installed: LxJsSource): String? {
        val content = installed.content
        if (content.isBlank()) return null
        contentShaMemo.get(content)?.let { return it }
        val sha = sha256Hex(content)
        contentShaMemo.put(content, sha)
        return sha
    }

    /** 本机是否已用「内容」核对过（清单带哈希 且 本机能算出本地哈希）。 */
    fun contentVerified(installed: LxJsSource?, cloud: MusicCloudSource): Boolean =
        installed != null && !cloud.sha256.isNullOrBlank() && contentSha(installed) != null

    fun summary(sources: List<LxJsSource>, cloud: List<MusicCloudSource>): String {
        if (cloud.isEmpty()) return "清单为空，可手动导入 .js / ZIP"
        val installed = cloud.count { installedOf(sources, it) != null }
        return if (installed == 0) "共 ${cloud.size} 条可选，均需联网获取" else "已获取 $installed/${cloud.size} 条"
    }

    /**
     * R121：列表按收录日期倒序（新 → 旧），清单里的书写顺序不再决定谁先出现。
     *
     * 三条口径：
     * 1. 用 [MusicCloudSource.added] 的字符串直接比——`YYYY-MM-DD` 定长，字典序等于时间序，不用解析成日期；
     * 2. 没标日期的沉到最后：`""` 在降序里自然排末尾，不会因为「空字符串最小」被顶到最前面；
     * 3. 同一天的多条保持清单原顺序（Kotlin 的 sortedWith 是稳定排序）——日期只用来分组，不替作者决定内部先后。
     */
    fun sortedByDate(list: List<MusicCloudSource>): List<MusicCloudSource> =
        list.sortedWith(compareByDescending { normalizeDate(it.added) })

    /** 日期归一：只认 `YYYY-MM-DD` 形状，其它写法（`2026/12/26`、`12-26`、`近期`）一律当「未标」处理。 */
    fun normalizeDate(raw: String): String {
        val text = raw.trim()
        if (text.length != 10) return ""
        val okShape = text[4] == '-' && text[7] == '-' &&
            text.filterIndexed { i, _ -> i != 4 && i != 7 }.all { it.isDigit() }
        return if (okShape) text else ""
    }

    /** 卡片/弹窗上的日期标签：`12-26 收录`；未标日期时明说「未标日期」，不显示一个假的今天。 */
    fun dateLabel(cloud: MusicCloudSource): String {
        val date = normalizeDate(cloud.added)
        return if (date.isBlank()) "未标日期" else date.substring(5) + " 收录"
    }

    /** 清单里最晚的日期：给列表头一行「最近收录于 …」用，全没标时返回空串。 */
    fun latestDate(list: List<MusicCloudSource>): String =
        list.map { normalizeDate(it.added) }.filter { it.isNotBlank() }.maxOrNull() ?: ""

    fun statusLabel(
        state: MusicCloudState,
        installedVersion: String?,
        cloudVersion: String,
        /** R120：本机内容摘要前 8 位；给出时文案会显示「本机 3f2a1b9c」便于对照。 */
        localSha8: String? = null,
    ): String = when (state) {
        MusicCloudState.CONTENT_CHANGED ->
            "v" + cloudVersion + " 版本号没变，但内容已不同" +
                (localSha8?.let { "（本机 " + it + "）" } ?: "") + "，点击按内容更新"
        MusicCloudState.NOT_INSTALLED -> "未获取 · 点击从云端获取"
        MusicCloudState.INSTALLED -> "已获取 v" + (installedVersion ?: cloudVersion) + "（与清单一致）"
        MusicCloudState.OUTDATED -> "云端有新版 v" + cloudVersion + "，点击更新"
        MusicCloudState.LOCAL_NEWER ->
            "本机 v" + (installedVersion ?: "?") + " 高于清单 v" + cloudVersion + "（清单可能滞后，已阻止降级）"
    }

    /** 清单读取结果的一行说明：命中线路 + 清单自述更新时间 + 本地读取时刻，用于核对「是不是旧缓存」。 */
    fun catalogLine(catalog: MusicCloudCatalog): String {
        val origin = if (catalog.fromRemote) {
            catalog.origin.ifBlank { "云端" }
        } else {
            "兜底（代码内置）"
        }
        val updated = catalog.updated.ifBlank { "未标注" }
        val signature = if (catalog.fromRemote) {
            MusicCloudSignature.label(catalog.signature)
        } else {
            "内置兜底（无需签名）"
        }
        return "清单：" + origin + " · 更新于 " + updated + " · 读取于 " + formatTime(catalog.fetchedAt) +
            " · " + signature
    }

    private fun formatTime(ms: Long): String = if (ms <= 0L) {
        "-"
    } else {
        java.text.SimpleDateFormat("MM-dd HH:mm", java.util.Locale.CHINA).format(java.util.Date(ms))
    }

    /**
     * 下载线路（未探活，固定顺序）：统一由 [GithubAccel] 生成——GitHub 地址套加速前缀 + 官方直连，
     * jsDelivr 等非 GitHub 地址原样保留。与「检查更新」共用同一张线路表。
     */
    fun candidateUrls(source: MusicCloudSource): List<String> =
        source.urls.flatMap { url -> GithubAccel.candidates(url).map { it.url } }.distinct()

    /** 探活后的线路（最快优先）：真正下载时用这个，探活结果 10 分钟内复用。 */
    suspend fun orderedUrls(source: MusicCloudSource): List<String> =
        source.urls.flatMap { url -> GithubAccel.orderedUrls(url) }.distinct()

    /** 读云端清单；全失败时用 [FALLBACK]。 */
    suspend fun loadCatalog(context: Context): MusicCloudCatalog = readCatalog(context, force = false)

    /**
     * R114 强制刷新：清掉加速层的 10 分钟探活缓存、让 jsDelivr 清一次自己的缓存、给 raw 加时间戳。
     * 用于「我刚改了清单仓库，应用里却还是旧内容」——普通读取会命中 CDN 旧副本。
     */
    suspend fun refreshCatalog(context: Context): MusicCloudCatalog = readCatalog(context, force = true)

    private suspend fun readCatalog(context: Context, force: Boolean): MusicCloudCatalog {
        val primary = CATALOG_URLS.first()
        var purgeOk = false
        if (force) {
            GithubAccel.invalidate(primary)
            purgeOk = purgeJsdelivr()
        }
        // 主地址先过加速层探活（raw 在部分网络下不可直连）；探不通就保留原地址，后续仍按兜底顺序试。
        val ordered = runCatching { GithubAccel.orderedUrls(primary, force) }
            .getOrDefault(listOf(primary))
        // 强制刷新时把 jsDelivr 提前：它刚被 purge，是唯一能立刻反映仓库改动的线路。
        val jsdelivrFirst = CATALOG_URLS.filter { it.contains("jsdelivr", ignoreCase = true) }
        val lines = buildList {
            if (force) addAll(jsdelivrFirst)
            addAll(ordered)
            addAll(CATALOG_URLS.drop(1))
        }.distinct()
        // 「有没有变」按清单全文哈希判，而不是按 `updated` 日期：同一天改两次日期不变，会误报「与上次一致」。
        val previousSha = prefs(context).getString(KEY_CATALOG_SHA, null)

        var lastError: String? = null
        for (url in lines) {
            val target = if (force) withCacheBuster(url) else url
            val text = fetchCatalogText(target)
            if (text.isNullOrBlank()) {
                lastError = "线路无内容 @ " + hostOf(target)
                continue
            }
            val parsed = parseCatalogDocument(text)
            if (parsed.first.isEmpty()) {
                lastError = "云端清单格式无法识别 @ " + hostOf(target)
                continue
            }
            // R115 fail closed：远端清单一律要求签名通过，未签名/验不过的线路直接作废。
            // 只靠 sha256 的话，改了清单仓库就能把任意脚本写成「校验通过」，等于自证。
            val signature = MusicCloudSignature.verify(text, fetchCatalogText(signedUrl(target)))
            if (signature != MusicCloudSignature.Result.SIGNED) {
                lastError = "清单" + MusicCloudSignature.label(signature) + " @ " + hostOf(target)
                continue
            }
            val origin = originLabel(url)
            val unchanged = !previousSha.isNullOrBlank() && sha256Hex(text) == previousSha
            val message = if (force && unchanged) {
                "强制刷新后清单内容与上次完全一致（updated=" +
                    parsed.second.ifBlank { "未标注" } + "，命中 " + origin + "）" +
                    (if (purgeOk) "；已请求 jsDelivr 清缓存" else "；jsDelivr 清缓存请求未成功") +
                    "。刚改过清单仓库时，raw 侧通常还要 5–10 分钟，稍后再刷新即可。"
            } else {
                null
            }
            rememberCatalogState(context, force, parsed.second, sha256Hex(text))
            return MusicCloudCatalog(
                sources = parsed.first,
                fromRemote = true,
                message = message,
                origin = origin,
                updated = parsed.second,
                fetchedAt = System.currentTimeMillis(),
                forced = force,
                signature = signature,
            )
        }
        return MusicCloudCatalog(
            FALLBACK,
            fromRemote = false,
            message = "云端清单不可用（" + (lastError ?: "网络异常") + "），已用随版本兜底清单",
            origin = "兜底（代码内置）",
            fetchedAt = System.currentTimeMillis(),
            forced = force,
            signature = MusicCloudSignature.Result.SIGNED,
            signatureNote = lastError ?: "",
        )
    }

    /** 让 jsDelivr 清掉这份清单的缓存；失败不影响后续取，只是回到「可能仍是旧副本」。 */
    private suspend fun purgeJsdelivr(): Boolean =
        runCatching { MusicSourceStore.fetchUrlText(PURGE_URL).text?.contains("finished") == true }
            .getOrDefault(false)

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    /** 记下这次见到的 `updated` 与强制刷新时刻；只用于下一次判断「是不是还停在同一个版本」。 */
    private fun rememberCatalogState(context: Context, force: Boolean, updated: String, sha: String) {
        val editor = prefs(context).edit()
        if (force) editor.putLong(KEY_CATALOG_FORCE_AT, System.currentTimeMillis())
        if (updated.isNotBlank()) editor.putString(KEY_CATALOG_UPDATED, updated)
        if (sha.isNotBlank()) editor.putString(KEY_CATALOG_SHA, sha)
        editor.apply()
    }

    /**
     * 给 raw 地址加秒级唯一参数：CDN 缓存键含查询串，理论上能绕开旧副本；
     * GitHub raw 会忽略未知查询参数，不影响取内容。jsDelivr 无参数可用，保持原样。
     */
    private fun withCacheBuster(url: String): String {
        // raw 与 jsDelivr 都按查询串区分缓存键；强制刷新时所有线路都带时间戳，避免 CDN 旧副本。
        val sep = if (url.contains('?')) '&' else '?'
        return url + sep + "nocache=" + (System.currentTimeMillis() / 1000L)
    }

    /**
     * 拼签名地址：后缀必须插在查询串**之前**，否则 `...json?nocache=169… .sig` 会请求到一个不存在的路径。
     */
    private fun signedUrl(url: String): String {
        val query = url.indexOf('?')
        val suffix = MusicCloudSignature.SIGNATURE_SUFFIX
        return if (query < 0) url + suffix else url.substring(0, query) + suffix + url.substring(query)
    }

    /** 取清单文本；与取脚本共用同一套超时、大小上限与错误归类。 */
    private suspend fun fetchCatalogText(url: String): String? =
        MusicSourceStore.fetchUrlText(url).text

    /** 线路标签：直接显示命中的主机，加上「加速」区分，排查「哪条线拿到了内容」。 */
    fun originLabel(url: String): String {
        val host = hostOf(url)
        return when {
            host.equals("raw.githubusercontent.com", true) -> "GitHub raw 直连"
            host.contains("jsdelivr", true) -> "jsDelivr"
            host.contains("githubusercontent", true) || host.contains("github.com", true) -> "GitHub " + host
            else -> host + "（加速）"
        }
    }

    /** 解析清单：返回「条目列表 + 清单自述的 updated」。 */
    fun parseCatalogDocument(text: String): Pair<List<MusicCloudSource>, String> {
        val root = runCatching { JSONObject(text) }.getOrNull() ?: return emptyList<MusicCloudSource>() to ""
        return parseCatalog(text) to root.optString("updated").trim()
    }

    /** 解析云端清单 JSON：{"sources":[{id,name,version,author,license,platforms,note,urls,recommended}]} */
    fun parseCatalog(text: String): List<MusicCloudSource> {
        val root = runCatching { JSONObject(text) }.getOrNull() ?: return emptyList()
        val array = root.optJSONArray("sources") ?: return emptyList()
        val out = mutableListOf<MusicCloudSource>()
        for (i in 0 until array.length()) {
            val item = array.optJSONObject(i) ?: continue
            val rawId = item.optString("id").trim()
            val name = item.optString("name").trim()
            if (rawId.isBlank() || name.isBlank()) continue
            val urlArray = item.optJSONArray("urls") ?: continue
            val urls = buildList {
                for (j in 0 until urlArray.length()) {
                    val u = urlArray.optString(j).trim()
                    if (u.startsWith("https://") || u.startsWith("http://")) add(u)
                }
            }
            if (urls.isEmpty()) continue
            out.add(
                MusicCloudSource(
                    id = if (rawId.startsWith(ID_PREFIX)) rawId else ID_PREFIX + rawId,
                    displayName = name,
                    version = item.optString("version").ifBlank { "1.0" },
                    author = item.optString("author").ifBlank { "未知作者" },
                    license = item.optString("license").ifBlank { "未声明" },
                    platforms = item.optString("platforms"),
                    note = item.optString("note"),
                    urls = urls,
                    recommended = item.optBoolean("recommended", false),
                    sha256 = item.optString("sha256").trim().lowercase().ifBlank { null },
                    // R121：日期只做排序与展示，不参与「要不要更新」的判定（那是 R120 内容哈希的事）。
                    // 形状不合法的日期在 normalizeDate 里被判为「未标」，避免 `2026/12/26` 这类写法把列表顺序搞乱。
                    added = item.optString("added").trim(),
                    risk = item.optString("risk").trim(),
                )
            )
        }
        return out
    }

    /**
     * 下载并安装一条云端音源：逐条线路尝试（加速 → 直连），内容必须能被 [MusicSourceStore.parseLxJs] 解析。
     * 固定 id 保证重复获取只更新脚本，不会堆出多份。
     *
     * R114：本机版本高于清单版本时**拒绝**安装——清单滞后或被手动装了新版时，点卡片应当是「无操作 + 说明」，
     * 而不是把可用脚本悄悄换成旧版。真要旧版走 [rollbackToFallback]（显式意图）。
     */
    suspend fun install(
        context: Context,
        cloud: MusicCloudSource,
        probeTemplate: List<AccelRoute>? = null,
    ): Result<LxJsSource> {
        val installed = MusicSourceStore.lxSources(context).firstOrNull { it.id == cloud.id }
        if (installed != null && compareVersion(installed.version, cloud.version) > 0) {
            return Result.failure(
                IllegalStateException(
                    "本机已装 v" + installed.version + "，高于清单 v" + cloud.version +
                        "；已阻止降级（清单可能滞后）。确需旧版请用「回滚到兜底」。"
                )
            )
        }
        // R120：清单声明的哈希与本机实际内容一致时直接返回，不白下一次（同版本号反复点「重新获取」很常见）
        if (installed != null) {
            val cloudSha = cloud.sha256?.trim()?.lowercase()?.takeIf { it.isNotBlank() }
            val localSha = contentSha(installed)
            if (cloudSha != null && localSha != null && cloudSha == localSha) return Result.success(installed)
        }
        return download(context, cloud, probeTemplate)
    }

    /** 回滚到代码内置的兜底清单条目：清单被改坏、或本机被升到清单外版本时的退路。 */
    suspend fun rollbackToFallback(context: Context, cloud: MusicCloudSource): Result<LxJsSource> {
        val builtin = FALLBACK.firstOrNull { it.id == cloud.id }
            ?: return Result.failure(
                IllegalStateException(
                    "代码内置兜底清单里没有「" + cloud.displayName + "」；云端新增条目无法回滚到内置版本，可改为删除后手动导入。"
                )
            )
        return download(context, builtin, null)
    }

    /** 只删本机脚本，不动云端清单：下次仍能一键重新获取。返回是否真的删掉了东西。 */
    fun removeInstalled(context: Context, cloud: MusicCloudSource): Boolean {
        val existed = MusicSourceStore.lxSources(context).any { it.id == cloud.id }
        if (existed) MusicSourceStore.removeLxSource(context, cloud.id)
        return existed
    }

    private suspend fun download(
        context: Context,
        cloud: MusicCloudSource,
        probeTemplate: List<AccelRoute>? = null,
    ): Result<LxJsSource> {
        val errors = mutableListOf<String>()
        // GitHub 线路先弹窗展示每条加速地址延迟并自动选最低延迟；批量安装时复用同一份探活顺序。
        var template = probeTemplate
        val ordered = mutableListOf<String>()
        for (raw in cloud.urls) {
            if (GithubAccel.isAccelerable(raw)) {
                val routes = if (template == null) {
                    try {
                        GithubAccelProbeHub.probeWithDialog(
                            rawUrl = raw,
                            title = "云端音源加速线路",
                            subtitle = "下载「${cloud.displayName}」前先探测各加速地址延迟，自动选择最低延迟线路",
                        ).also { template = it }
                    } catch (cancelled: GithubAccelProbeCancelledException) {
                        return Result.failure(IllegalStateException("已取消从云端获取"))
                    }
                } else {
                    GithubAccel.applyRanking(raw, template)
                }
                ordered += routes.map { it.url }
            } else {
                ordered += GithubAccel.orderedUrls(raw)
            }
        }
        val candidates = ordered.distinct()
        for (url in candidates) {
            kotlinx.coroutines.currentCoroutineContext().ensureActive()
            val fetched = MusicSourceStore.fetchUrlText(url)
            kotlinx.coroutines.currentCoroutineContext().ensureActive()
            val text = fetched.text
            if (text.isNullOrBlank()) {
                errors += (fetched.error ?: "空内容") + " @ " + hostOf(url)
                continue
            }
            val expected = cloud.sha256?.trim()?.lowercase()
            if (!expected.isNullOrBlank() && sha256Hex(text) != expected) {
                errors += "内容校验失败（上游可能已改动）@ " + hostOf(url)
                continue
            }
            if (MusicSourceStore.parseLxJs(text, url) == null) {
                errors += "脚本格式异常 @ " + hostOf(url)
                continue
            }
            return MusicSourceStore.installRemoteScript(
                context = context,
                text = text,
                sourceId = cloud.id,
                displayName = cloud.displayName,
                version = cloud.version,
                author = cloud.author,
                originUrl = url,
            )
        }
        val detail = errors.take(3).joinToString("；")
        return Result.failure(IllegalStateException("云端获取失败（已试 ${candidates.size} 条线路）：$detail"))
    }

    /** 为一批云端音源先弹一次加速探活弹窗，后续逐个安装复用同一份线路顺序（probeTemplate）。 */
    suspend fun probeTemplateFor(
        sources: List<MusicCloudSource>,
        title: String = "云端音源加速线路",
        subtitle: String = "下载前先探测各加速地址延迟，自动选择最低延迟线路",
    ): List<AccelRoute>? {
        val raw = sources.asSequence().flatMap { it.urls.asSequence() }
            .firstOrNull { GithubAccel.isAccelerable(it) } ?: return null
        return GithubAccelProbeHub.probeWithDialog(raw, title, subtitle)
    }

    /** 安装给定清单里的推荐项（或全部），返回成功条数与最后一条错误。 */
    suspend fun installRecommended(
        context: Context,
        sources: List<MusicCloudSource> = FALLBACK,
        onlyRecommended: Boolean = true,
    ): Pair<Int, String?> {
        var ok = 0
        var lastError: String? = null
        val chosen = sources.filter { !onlyRecommended || it.recommended }
        val template = probeTemplateFor(chosen) ?: null
        chosen.forEach { source ->
            install(context, source, template).onSuccess { ok++ }.onFailure { lastError = it.message }
        }
        return ok to lastError
    }

    /** 清单里 `sha256` 的比对口径：脚本全文按 UTF-8 取 SHA-256 十六进制小写。 */
    fun sha256Hex(text: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
        return digest.digest(text.toByteArray(Charsets.UTF_8)).joinToString("") { "%02x".format(it) }
    }

    private fun hostOf(url: String): String = runCatching {
        java.net.URI(url).host ?: url
    }.getOrDefault(url)

    /** 版本比较：忽略前缀 v，按 . 分段数值比较；缺段按 0。 */
    fun compareVersion(a: String?, b: String?): Int {
        fun parts(raw: String?): List<Int> = (raw ?: "")
            .trim()
            .removePrefix("v")
            .removePrefix("V")
            .substringBefore('-')
            .split('.')
            .map { it.takeWhile(Char::isDigit).toIntOrNull() ?: 0 }

        val left = parts(a)
        val right = parts(b)
        for (i in 0 until maxOf(left.size, right.size)) {
            val l = left.getOrElse(i) { 0 }
            val r = right.getOrElse(i) { 0 }
            if (l != r) return if (l < r) -1 else 1
        }
        return 0
    }
}

/** 进入音乐页时的提醒节流：点过「稍后」后在 [SNOOZE_DAYS] 天内不再自动弹。 */
object MusicSourcePromptPrefs {
    private const val PREFS = "music_sources_v2"
    private const val KEY_SNOOZE_UNTIL = "lx_prompt_snooze_until"
    private const val SNOOZE_DAYS = 3L
    private const val DAY_MS = 24L * 60L * 60L * 1000L

    /** 记「到什么时候为止别再自动弹」的时间戳，比较方式是 now < until，避免时钟回拨后误判。 */
    fun snooze(context: Context) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putLong(KEY_SNOOZE_UNTIL, System.currentTimeMillis() + SNOOZE_DAYS * DAY_MS)
            .apply()
    }

    fun isSnoozed(context: Context): Boolean {
        val until = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getLong(KEY_SNOOZE_UNTIL, 0L)
        return until > 0L && System.currentTimeMillis() < until
    }

    /** 「不再提醒」：写一个远期时间，除非用户手动打开面板，否则不再自动弹。 */
    fun muteForever(context: Context) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putLong(KEY_SNOOZE_UNTIL, Long.MAX_VALUE)
            .apply()
    }
}
