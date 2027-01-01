package com.toolbox.allinone.ui.screens

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.OpenInNew
import com.toolbox.allinone.ui.theme.QfHorizontalDivider as HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.toolbox.allinone.feel.QfAutoHideNavHost
import com.toolbox.allinone.feel.QfFlipCard
import com.toolbox.allinone.feel.QfScrambleText
import com.toolbox.allinone.feel.qfScrollVelocitySkew
import com.toolbox.allinone.feel.rememberQfScrollVelocitySkewConnection
import com.toolbox.allinone.feel.rememberQfScrollVelocitySkewState
import com.toolbox.allinone.ui.theme.FeatureHero
import com.toolbox.allinone.ui.theme.QfTopAppBarBack
import androidx.compose.ui.unit.sp
import com.toolbox.allinone.ui.theme.qfClickable

/**
 * 「源码参考与使用」：把上游项目、许可证和改动范围写成一份可查的清单。
 * 内容对齐仓库根目录的 THIRD_PARTY_NOTICES.md，界面只做可读化，不替代法律文本。
 */
private data class OssItem(
    val name: String,
    val license: String,
    val usage: String,
    val url: String = "",
    val ported: Boolean = false
)

private data class OssGroup(
    val title: String,
    val subtitle: String,
    val items: List<OssItem>
)

private val ossGroups = listOf(
    OssGroup(
        title = "源码级集成",
        subtitle = "上游代码经过移植或改写后随本项目一起编译分发",
        items = listOf(
            OssItem(
                name = "Legado 阅读",
                license = "GPL-3.0",
                usage = "TXT 分章算法、EPUB 目录与元数据、编码探测、书源规则引擎（XPath / JSONPath / JS）。移植进 :reader-core 与 app 内 io.legado 包，保留上游版权头。",
                url = "https://github.com/dlgt7/legado",
                ported = true
            ),
            OssItem(
                name = "FastShare（XNova-FastShare）",
                license = "MIT",
                usage = "局域网直连快传的发现报文、TLS 证书固定、控制帧、1 MiB 文件块、断点续传与 SHA-256 完成帧。协议与网络层移植进 filetools/direct，不引入其相机、配对与 Windows 端组件。",
                url = "https://github.com/XNova65/XNova-FastShare",
                ported = true
            ),
            OssItem(
                name = "网盘解析引擎（YunX）",
                license = "AGPL-3.0-or-later",
                usage = "网盘与媒体解析模块，作为 :feature-yunx 完整源码集成，保留上游命名空间与版权头；账号凭据改为 Keystore 加密存储。",
                url = "https://github.com/CYQawa/YunX",
                ported = true
            ),
            OssItem(
                name = "HivisionIDPhotos 证件照构图",
                license = "Apache-2.0",
                usage = "证件照构图参考 photo_adjuster 参数（头高约 62%、眼线 42%、头顶留白约 10%–12%），只借鉴构图模型；未引入 MODNet/ONNX 权重、抠图或换背景能力。",
                url = "https://github.com/Zeyi-Lin/HivisionIDPhotos",
                ported = true
            ),
            OssItem(
                name = "Lyrico",
                license = "Apache-2.0",
                usage = "跨平台同曲匹配：移植 MusicMatchUtils 的文本清洗、片段覆盖率、编辑距离/字符残差混合相似度与时长加权；适配为 LxSearchItem，并保留现场/伴奏/翻唱等版本标记拒绝。",
                url = "https://github.com/Replica0110/Lyrico",
                ported = true
            ),
            OssItem(
                name = "MeloX",
                license = "GPL-3.0",
                usage = "音乐模块歌词解析（LRC/YRC/QRC/KRC）、在线歌词兜底、播放恢复与音效均衡器参考并改写自 MeloX / MeloX-Android；保留上游版权说明，未复制其资源文件。",
                url = "https://github.com/lladlam/MeloX-Android",
                ported = true
            ),
            OssItem(
                name = "开源计算器解析参考（OpenCalc）",
                license = "GPL-3.0",
                usage = "小数阶乘 Gamma 近似（Lanczos）与阶乘边界处理改写为 Kotlin Double，用于科学计算器 x!；未复制界面或资源文件。",
                url = "https://github.com/Darkempire78/OpenCalc",
                ported = true
            ),
            OssItem(
                name = "开源换算单位参考（unitto）",
                license = "GPL-3.0",
                usage = "加速度、力、扭矩、流量四类标准换算因子校对后改写为项目内单位表；未引入上游框架或界面代码。",
                url = "https://github.com/sadellie/unitto",
                ported = true
            ),
            OssItem(
                name = "cpu-info",
                license = "Apache-2.0",
                usage = "设备信息页的电池、CPU 频率、无线/蜂窝、存储卷、传感器与温度采集逻辑改写自上游 DataProvider；已适配为清风工具箱本机采集，无联网上传。",
                url = "https://github.com/kamgurgul/cpu-info",
                ported = true
            )
        )
    ),
    OssGroup(
        title = "云端音源",
        subtitle = "由云端清单获取并经 sha256 校验后交给 QuickJS 执行，不随 APK 打包",
        items = listOf(
            OssItem(
                name = "墨澜聚合音源",
                license = "MIT",
                usage = "云端音源：应用从云端清单与上游仓库获取脚本（含 2.4.1 / 2.4.0 / 2.3.0 兜底），下载后校验 sha256 并由 QuickJS 执行；不修改脚本、不内置平台凭据。",
                url = "https://github.com/baiji6/molanyinyueyuan"
            ),
            OssItem(
                name = "星澜聚合音源",
                license = "MIT",
                usage = "云端音源：从云端清单获取 stellarwave 4.0.2 等脚本，下载后校验 sha256 并由 QuickJS 执行；不修改脚本、不内置平台凭据。",
                url = "https://github.com/xzh767/lxmusic-source-all"
            )
        )
    ),
    OssGroup(
        title = "数据与词库",
        subtitle = "随 APK 离线分发的开放数据，不含上游源代码",
        items = listOf(
            OssItem(
                name = "垃圾分类词库",
                license = "Apache-2.0 + MIT",
                usage = "5,593 条常见物品的分类词库，整理自 Lee-Jp/RefuseClassification 等五个开放数据项目，并按 GB/T 19095-2019 校订；词库随 APK 离线分发，页面在 ui/screens/GarbageSortScreen.kt。",
                url = "https://github.com/Lee-Jp/RefuseClassification",
                ported = true
            ),
            OssItem(
                name = "四柱古籍与城市表",
                license = "MIT + WTFPL + Public Domain",
                usage = "《三命通会》《穷通宝鉴》公开古籍整理、纳音/调候/日时断语、称骨骨重与男女命歌诀、城市经纬度表；数据随 APK 的 assets/bazi 分发，上游为 chxb/chenggu、Ficere/tianji、hkargc/paipan。",
                url = "https://github.com/chxb/chenggu",
                ported = true
            ),
            OssItem(
                name = "Moodist 双耳节拍",
                license = "MIT",
                usage = "δ/θ/α/β/γ 五段双耳节拍 WAV，作为白噪音页的离线音景；实时白/粉/棕噪音仍由本项目 AudioTrack 合成，未引入 Moodist 的网页播放器代码。",
                url = "https://github.com/remvze/moodist",
                ported = true
            ),
            OssItem(
                name = "SylarLong/iztro 2.6.5",
                license = "MIT",
                usage = "紫微斗数页在 QuickJS 中直接执行上游 UMD 脚本（assets/life/iztro-2.6.5.min.js），本地排盘与校验由页面自行桥接。",
                url = "https://github.com/SylarLong/iztro",
                ported = true
            ),
            OssItem(
                name = "bopo/najia 2.0.1",
                license = "MIT",
                usage = "六爻纳甲引擎按上游 Python 源码逐函数移植；卦辞来自上游 guaci.pkl 转换的 62 条离线 JS 数据，位于 assets/life/najia_guaci.json。",
                url = "https://github.com/bopo/najia",
                ported = true
            ),
            OssItem(
                name = "qjngbac/FoodGuard 1.0.8+9",
                license = "MIT",
                usage = "配料成分分析内置上游 foodguard.db（约 3.7MB，位于 assets/life/foodguard.db），离线查询食品添加剂与风险说明。",
                url = "https://github.com/qjngbac/FoodGuard",
                ported = true
            ),
            OssItem(
                name = "AndyZhuang/opencosmetics",
                license = "MIT",
                usage = "化妆品 INCI 对照内置上游 zh_inci_map.json（9,362 条中文名→INCI，位于 assets/life/inci_zh_map.json），离线双向查询。",
                url = "https://github.com/AndyZhuang/opencosmetics",
                ported = true
            ),
            OssItem(
                name = "HowToCook 菜谱数据",
                license = "Unlicense",
                usage = "菜谱大全内置 374 道离线菜谱（474KB 紧凑 JSON，位于 assets/life/howtocook_recipes.json），解析自上游 dishes 目录并清理 Markdown 注释。",
                url = "https://github.com/Anduin2017/HowToCook",
                ported = true
            )
        )
    ),
    OssGroup(
        title = "外部数据与接口",
        subtitle = "运行时访问的公开数据源或加速服务，不随 APK 分发其代码",
        items = listOf(
            OssItem(
                name = "60s API（Vikiboss/60s）",
                license = "MIT",
                usage = "每日简报、历史上的今天、今日热榜、金价行情、今日油价的数据来源；调用 https://60s.viki.moe 公开接口。",
                url = "https://github.com/vikiboss/60s"
            ),
            OssItem(
                name = "中国铁路 12306 公开数据与余票接口",
                license = "官方公开数据/接口",
                usage = "铁路余票离线内置 station_name.js 站名表（3,423 站，294KB），余票与经停查询调用 12306 公开接口。"
            ),
            OssItem(
                name = "Radio Browser 公开电台目录",
                license = "公开社区接口",
                usage = "在线电台的国内/国际热门与名称搜索数据来源；调用 https://de1.api.radio-browser.info 公开目录。"
            ),
            OssItem(
                name = "gh-proxy 加速线路",
                license = "MIT",
                usage = "GitHub 加速线路协议参考（hunshcn/gh-proxy）：应用内更新下载使用公开加速线路并自动回退官方直连，未复制其源码。",
                url = "https://github.com/hunshcn/gh-proxy"
            )
        )
    ),
    OssGroup(
        title = "基础框架",
        subtitle = "AndroidX / Kotlin 官方组件，未修改源码",
        items = listOf(
            OssItem("Jetpack Compose · Material 3", "Apache-2.0", "全部界面与主题系统"),
            OssItem("Navigation Compose", "Apache-2.0", "页面栈与转场动画"),
            OssItem("Room · WorkManager", "Apache-2.0", "本地数据库与后台任务"),
            OssItem("Media3 / ExoPlayer", "Apache-2.0", "视频与音频播放、HLS/DASH"),
            OssItem("Glance AppWidget", "Apache-2.0", "桌面小组件"),
            OssItem("CameraX", "Apache-2.0", "扫码与拍摄能力"),
            OssItem("Kotlin Coroutines", "Apache-2.0", "异步与并发")
        )
    ),
    OssGroup(
        title = "界面与媒体",
        subtitle = "第三方视觉、播放与图片库",
        items = listOf(
            OssItem("Haze", "Apache-2.0", "液态玻璃主题的毛玻璃背景与模糊层", "https://github.com/chrisbanes/haze"),
            OssItem("Compose Shimmer", "Apache-2.0", "列表与详情加载态的微光骨架屏", "https://github.com/valentinilk/compose-shimmer"),
            OssItem("Coil", "Apache-2.0", "图片加载与缓存"),
            OssItem("FFmpegKit（maintained fork）", "LGPL-3.0", "音视频转码；使用 full 变体，未启用 GPL 组件"),
            OssItem("Jaudiotagger（Adonai fork）", "LGPL-2.1", "音乐标签、内嵌封面与歌词读写"),
            OssItem("Kizitonwose Calendar 2.10.1", "MIT", "开源月历：HorizontalCalendar 分页月历，叠加既有农历/节气/节日。", "https://github.com/kizitonwose/Calendar"),
            OssItem("Reorderable 3.1.0", "Apache-2.0", "快捷入口排序：长按拖动手柄拖动排序，保留上下微调。", "https://github.com/Calvin-LL/Reorderable"),
            OssItem("Vico 3.2.3", "Apache-2.0", "阅读统计 7 日趋势折线图。", "https://github.com/patrykandpatrick/vico"),
            OssItem("Accompanist Lyrics Core 0.4.5", "Apache-2.0", "歌词解析：AutoParser 支持 TTML、Lyricify 音节、增强 LRC 与 Kugou KRC。", "https://mocharealm.com/open-source"),
            OssItem("Telephoto 0.19.0", "Apache-2.0", "看图页缩放/平移：zoomable + zoomable-image。", "https://github.com/saket/telephoto")
        )
    ),
    OssGroup(
        title = "解析与网络",
        subtitle = "文本解析、脚本、归档与网络协议栈",
        items = listOf(
            OssItem("OkHttp · Okio", "Apache-2.0", "全部联网请求与流式下载"),
            OssItem("Gson", "Apache-2.0", "书源、云枢与本地配置的 JSON 序列化"),
            OssItem("Jsoup", "MIT", "阅读书源、IPTV EPG 与影视页面 HTML 解析"),
            OssItem("lunar-java 1.7.9", "MIT", "公历与农历互转，用于八字、黄历与六爻；无传递依赖"),
            OssItem("Jayway JsonPath · json-smart", "Apache-2.0", "书源 JSONPath 规则"),
            OssItem("Mozilla Rhino", "MPL-2.0", "书源 JS 规则运行时，每个书源独立实例"),
            OssItem("QuickJS wrapper", "待核验", "音乐模块 LxJs 脚本引擎；二进制来源仍在补充授权材料"),
            OssItem("PDFBox-Android", "Apache-2.0", "PDF 预览与文本抽取"),
            OssItem("Commons Compress", "Apache-2.0", "ZIP / 7z / TAR 解包"),
            OssItem("Zip4j 2.11.6", "Apache-2.0", "创建 AES-256 加密 ZIP，解密并解压加密 ZIP；文件浏览器压缩与解压弹窗使用。", "https://github.com/srikanth-lingala/zip4j"),
            OssItem("Junrar 8.1.2", "UnRAR License", "RAR 归档目录读取与解压，支持带密码 RAR；仅做解压，不复刻 RAR 压缩算法。", "https://github.com/junrar/junrar"),
            OssItem("uuid-creator 6.1.1", "MIT", "随机工具「标识符」页生成 UUID v4 与时间有序 UUID v7。", "https://github.com/f4b6a3/uuid-creator"),
            OssItem("ulid-creator 5.2.4", "MIT", "随机工具「标识符」页生成 26 位 ULID（Crockford Base32）。", "https://github.com/f4b6a3/ulid-creator"),
            OssItem("juniversalchardet 2.5.1", "LGPL-2.1-or-later", "文本编码探测兜底，辅助识别无 BOM 的 GB18030、Big5 与单字节编码。", "https://github.com/albfernandez/juniversalchardet"),
            OssItem("SunCalc 3.11", "Apache-2.0", "天气页日月天象：本地计算当日日出日落、民用晨昏光、日月方位、月相与照亮比例。", "https://github.com/shredzone/commons-suncalc"),
            OssItem("XZ for Java 1.12", "0BSD", "配合 Commons Compress 解压 TAR.XZ 与单文件 XZ；TAR.GZ/TGZ 与 GZ 同步支持。", "https://github.com/tukaani-project/xz-java"),
            OssItem("pinyin4j 2.5.1", "BSD-2-Clause", "文字工具「拼音」页：中文转全拼、数字声调、声调符号与首字母，非中文字符原样保留。", "https://github.com/belerweb/pinyin4j"),
            OssItem("IPAddress 5.6.2", "Apache-2.0", "网络诊断「IP 子网」页：解析 IPv4/IPv6 与 CIDR，计算子网范围、掩码、广播地址和可用主机数。", "https://github.com/seancfoley/IPAddress"),
            OssItem("Metadata Extractor 2.22.0", "Apache-2.0", "图片信息页扩展元数据：读取 XMP、IPTC、ICC 与更多 EXIF、文件结构信息。", "https://github.com/drewnoakes/metadata-extractor"),
            OssItem("Adobe XMPCore 6.1.11", "BSD-3-Clause", "随 Metadata Extractor 引入的 XMP 解析库，用于读取 XMP 属性。", "https://www.adobe.com/devnet/xmp/library/eula-xmp-library-java.html"),
            OssItem("Brotli Decoder 0.1.2", "MIT", "文件浏览器与归档预览支持 .br 单文件解压及 .tar.br 归档解压、条目预览。", "https://github.com/google/brotli"),
            OssItem("commonmark-java 0.21.0", "BSD-2-Clause", "Markdown 渲染。", "https://github.com/commonmark/commonmark-java"),
            OssItem("ZXing Core 3.5.3", "Apache-2.0", "二维码生成与识别。", "https://github.com/zxing/zxing"),
            OssItem("Apache POI 6.0.0", "Apache-2.0", "Office 旧版文档：.xls/.doc/.ppt 读取与 CSV→BIFF8 .xls 导出；不含 poi-ooxml。", "https://poi.apache.org/"),
            OssItem("dnsjava 3.6.5", "BSD-3-Clause", "网络诊断 DNS 模式：A/AAAA/MX/TXT/NS/CNAME/SOA/SRV/CAA/PTR 记录与 TTL/RDATA。", "https://github.com/dnsjava/dnsjava"),
            OssItem("exp4j 0.4.8", "Apache-2.0", "计算器表达式求值：函数、常量、幂、取模与角度制三角函数。", "https://github.com/fasseg/exp4j"),
            OssItem("Apache Commons Math 3.6.1", "Apache-2.0", "计算器统计增强：均值/中位数/方差/标准差/四分位与线性回归。", "https://commons.apache.org/proper/commons-math/"),
            OssItem("JSR-385 unit-api 2.2", "BSD-3-Clause", "单位换算增强：标准单位与量纲接口。", "https://github.com/unitsofmeasurement/unit-api"),
            OssItem("Indriya 2.2.4", "BSD-3-Clause", "单位换算增强：SI 注册表与 UnitConverter，提供电学/磁学/放射性/光学等 18 类扩展。", "https://github.com/unitsofmeasurement/indriya"),
            OssItem("uom-lib-common 2.2", "BSD-3-Clause", "随 Indriya 引入的 Units of Measurement 公共服务库。", "https://github.com/unitsofmeasurement/uom-lib")
        )
    )
)
@Composable
fun OpenSourceScreen(onBack: () -> Unit = {}) {
    val context = LocalContext.current
    val listState = rememberLazyListState()
    val skewState = rememberQfScrollVelocitySkewState()
    val skewConnection = rememberQfScrollVelocitySkewConnection(skewState, listState)
    QfAutoHideNavHost(
        modifier = Modifier.fillMaxSize(),
        topBar = {
            QfTopAppBarBack(
                onBack = onBack,
                title = "开源与合规",
                subtitle = "上游项目、许可证与本地改动"
            )
        },
    ) { topInset ->
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize().nestedScroll(skewConnection),
            contentPadding = PaddingValues(start = 16.dp, top = topInset + 10.dp, end = 16.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                FeatureHero(
                    title = "源码参考与使用",
                    titleContent = {
                        QfScrambleText(
                            text = "源码参考与使用",
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    },
                    subtitle = "用到的上游项目、许可证，以及改了什么；每条都能追溯到具体模块。",
                    icon = Icons.Default.Code,
                    eyebrow = "透明与可追溯",
                    accent = MaterialTheme.colorScheme.primary
                )
            }
            item { LicenseCard() }
            ossGroups.forEach { group ->
                item {
                    Column(Modifier.padding(top = 6.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(group.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(
                            group.subtitle,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                itemsIndexed(group.items) { index, item ->
                    Box(Modifier.fillMaxWidth().qfScrollVelocitySkew(skewState, index)) {
                        OssRow(item) { openUrl(context, item.url) }
                    }
                }
            }
            item { UsageNotesCard() }
        }
    }
}

@Composable
private fun LicenseCard() {
    QfFlipCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        label = "本项目许可",
        frontDescription = "本项目许可摘要，点按查看许可文件",
        backDescription = "许可文件清单，点按翻回摘要",
        front = {
            Surface(
                modifier = Modifier.fillMaxWidth().fillMaxHeight(),
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.10f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.22f))
            ) {
                Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                        Icon(Icons.Default.Description, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
                        Text("本项目许可", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    }
                    Text(
                        "清风工具箱以 AGPL-3.0 发布。上游代码的版权归各自作者所有，本项目的修改不改变其原有许可；" +
                            "分发本应用时应同时提供本项目的完整源码。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        "点按查看许可文件",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        },
        back = {
            Surface(
                modifier = Modifier.fillMaxWidth().fillMaxHeight(),
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.10f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.22f))
            ) {
                Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                        Icon(Icons.Default.Description, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
                        Text("许可全文与 NOTICE", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    }
                    Text(
                        "许可全文与 NOTICE 随源码提供：licenses/、reader-core/NOTICE/、app/src/main/assets/licenses/FASTSHARE_MIT.txt、LYRICO_APACHE-2.0.txt、GARBAGE_SORT_NOTICE.txt、MOODIST_MIT.txt、BAZI_NOTICE.txt、MOLAN_NOTICE.txt、CALC_REF_GPL-3.0.txt、UNIT_REF_GPL-3.0.txt。",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        "点按翻回摘要",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
    )
}

@Composable
private fun OssRow(item: OssItem, onOpen: () -> Unit) {
    val clickable = if (item.url.isNotBlank()) Modifier.qfClickable(onOpen) else Modifier
    Surface(
        modifier = Modifier.fillMaxWidth().then(clickable),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.42f))
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(item.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                if (item.ported) {
                    Surface(shape = RoundedCornerShape(6.dp), color = MaterialTheme.colorScheme.tertiary.copy(alpha = 0.14f)) {
                        Text(
                            "已移植",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                        )
                    }
                }
                Surface(shape = RoundedCornerShape(6.dp), color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)) {
                    Text(
                        item.license,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                    )
                }
                if (item.url.isNotBlank()) {
                    Icon(Icons.Default.OpenInNew, null, Modifier.size(14.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Text(
                item.usage,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                lineHeight = 17.sp
            )
        }
    }
}

@Composable
private fun UsageNotesCard() {
    Surface(
        modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.42f))
    ) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("使用与引用说明", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
            NoteLine("保留署名", "上游文件保留原始版权头；带「已移植」标记的模块是源码级移植，不是 AAR 或二进制引用。")
            NoteLine("修改披露", "移植代码的适配改动记录在 src/reports/ 与 THIRD_PARTY_NOTICES.md，可按模块追溯。")
            NoteLine("按需联网", "解析类功能只访问你主动填入的书源、网盘或接口；不采集设备标识，不内置统计 SDK。")
            NoteLine("免责", "第三方在线服务的接口可能随时变更或失效；请遵守对应服务的使用条款，不要用于绕过付费或版权限制。")
        }
    }
}

@Composable
private fun NoteLine(title: String, detail: String) {
    Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
        Text(title, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
        Text(
            detail,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            lineHeight = 17.sp
        )
    }
}

private fun openUrl(context: Context, url: String) {
    if (url.isBlank()) return
    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
}
