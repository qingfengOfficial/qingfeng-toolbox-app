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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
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
        subtitle = "上游代码经过移植或改造后随本项目一起编译分发",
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
                name = "网盘解析引擎（上游源码）",
                license = "AGPL-3.0-or-later",
                usage = "网盘与媒体解析模块，作为 :feature-yunx 完整源码集成，保留上游命名空间与版权头；账号凭据改为 Keystore 加密存储。",
                url = "https://github.com/CYQawa/YunX",
                ported = true
            ),
            OssItem(
                name = "HivisionIDPhotos 证件照构图",
                license = "Apache-2.0",
                usage = "参考 photo_adjuster 的构图模型：上游用 head_measure_ratio=0.20、head_height_ratio=0.45；Android FaceDetector 只给瞳距，口径不同，清风换算为头高约 62%、眼线 42%，头顶留白约 10%–12%。未引入 MODNet/ONNX 权重，也不做抠图、换背景或换装。",
                url = "https://github.com/Zeyi-Lin/HivisionIDPhotos",
                ported = true
            ),
            OssItem(
                name = "墨澜聚合音源",
                license = "MIT",
                usage = "2.3.0 脚本原样随 APK 分发，用户点击安装后作为普通 LX 音源运行：聚合 QQ / 网易云 / 酷我 / 酷狗 / 咪咕等后端与音质列表，由现有 QuickJS 运行时执行。未改写脚本，也不保证各平台曲目始终可用。",
                url = "https://github.com/baiji6/molanyinyueyuan",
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
                usage = "音乐模块的交互与视觉参考实现。只参考结构与交互，不复制其资源文件。",
                url = "",
                ported = false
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
                usage = "《三命通会》《穷通宝鉴》公开古籍整理、纳音/调候/日时断语、骨重与城市经纬度表；数据来自 Voyage APK assets/bazi，上游为 chxb/chenggu、Ficere/tianji、hkargc/paipan。页面与排盘在 bazi/BaziCalculator.kt、ui/screens/BaziScreen.kt。",
                url = "https://github.com/chxb/chenggu",
                ported = true
            ),
            OssItem(
                name = "Moodist 双耳节拍",
                license = "MIT",
                usage = "δ/θ/α/β/γ 五段双耳节拍 WAV，作为白噪音页的离线音景；实时白/粉/棕噪音仍由本项目 AudioTrack 合成，未引入 Moodist 的网页播放器代码。",
                url = "https://github.com/remvze/moodist",
                ported = true
            )
        )
    ),
    OssGroup(
        title = "基础框架",
        subtitle = "AndroidX / Kotlin 官方组件，未修改源码",
        items = listOf(
            OssItem("Jetpack Compose · Material 3", "Apache-2.0", "全部界面与主题系统"),
            OssItem("Navigation Compose", "Apache-2.0", "页面栈与转场动画"),
            OssItem("Room · WorkManager · DataStore", "Apache-2.0", "本地数据、后台任务与偏好存储"),
            OssItem("Media3 / ExoPlayer", "Apache-2.0", "视频与音频播放、HLS/DASH"),
            OssItem("Glance AppWidget", "Apache-2.0", "桌面小组件"),
            OssItem("CameraX", "Apache-2.0", "扫码与拍摄能力"),
            OssItem("Kotlin Coroutines", "Apache-2.0", "异步与并发"),
            OssItem("Accompanist Permissions", "Apache-2.0", "运行时权限申请封装")
        )
    ),
    OssGroup(
        title = "界面与媒体",
        subtitle = "第三方视觉、播放与图片库",
        items = listOf(
            OssItem("Haze", "Apache-2.0", "液态玻璃主题的毛玻璃背景与模糊层", "https://github.com/chrisbanes/haze"),
            OssItem("Coil", "Apache-2.0", "图片加载与缓存"),
            OssItem("FFmpegKit（maintained fork）", "LGPL-3.0", "音视频转码；使用 full 变体，未启用 GPL 组件"),
            OssItem("Jaudiotagger（Adonai fork）", "LGPL-2.1", "音乐标签、内嵌封面与歌词读写")
        )
    ),
    OssGroup(
        title = "解析与网络",
        subtitle = "文本解析、脚本与 HTTP 栈",
        items = listOf(
            OssItem("OkHttp · Okio", "Apache-2.0", "全部联网请求与流式下载"),
            OssItem("Gson", "Apache-2.0", "书源、云枢与本地配置的 JSON 序列化"),
            OssItem("Jsoup", "MIT", "HTML/XHTML 正文抽取与容错解析"),
            OssItem("JsoupXpath", "Apache-2.0", "书源 XPath 规则"),
            OssItem("Jayway JsonPath · json-smart", "Apache-2.0", "书源 JSONPath 规则"),
            OssItem("Mozilla Rhino", "MPL-2.0", "书源 JS 规则运行时，每个书源独立实例"),
            OssItem("QuickJS wrapper", "待核验", "音乐模块 LxJs 脚本引擎；二进制来源仍在补充授权材料"),
            OssItem("PDFBox-Android", "Apache-2.0", "PDF 预览与文本抽取"),
            OssItem("Commons Compress", "Apache-2.0", "ZIP / 7z / TAR 解包"),
            OssItem("commonmark-java", "BSD-2-Clause", "Markdown 渲染"),
            OssItem("ZXing Core", "Apache-2.0", "二维码生成与识别")
        )
    )
)

@Composable
fun OpenSourceScreen(onBack: () -> Unit = {}) {
    val context = LocalContext.current
    LazyColumn(
        modifier = Modifier.fillMaxSize().statusBarsPadding(),
        contentPadding = PaddingValues(start = 16.dp, top = 8.dp, end = 16.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            QfTopAppBarBack(
                onBack = onBack,
                title = "开源与合规",
                subtitle = "上游项目、许可证与本地改动"
            )
        }
        item {
            FeatureHero(
                title = "源码参考与使用",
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
            items(group.items) { item ->
                OssRow(item) { openUrl(context, item.url) }
            }
        }
        item { UsageNotesCard() }
    }
}

@Composable
private fun LicenseCard() {
    Surface(
        modifier = Modifier.fillMaxWidth(),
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
                "许可全文与 NOTICE 随源码提供：licenses/、reader-core/NOTICE/、app/src/main/assets/licenses/FASTSHARE_MIT.txt、LYRICO_APACHE-2.0.txt、GARBAGE_SORT_NOTICE.txt、MOODIST_MIT.txt、BAZI_NOTICE.txt、MOLAN_NOTICE.txt。",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary
            )
        }
    }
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
