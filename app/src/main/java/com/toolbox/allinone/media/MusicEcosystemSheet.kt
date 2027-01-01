package com.toolbox.allinone.media

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FileOpen
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.AlertDialog
import com.toolbox.allinone.ui.theme.QfButton as Button
import com.toolbox.allinone.ui.theme.QfCircularProgressIndicator as CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import com.toolbox.allinone.ui.theme.QfOutlinedButton as OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import com.toolbox.allinone.ui.theme.QfTextButton as TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.toolbox.allinone.ui.theme.LocalThemeDark
import com.toolbox.allinone.update.GithubAccel
import com.toolbox.allinone.update.GithubAccelProbeCancelledException
import com.toolbox.allinone.update.GithubAccelProbeHub
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import ui.feice.mochi.basic.MochiTextField
import ui.feice.mochi.material3.MochiMaterialTheme


/**
 * 音源生态设置（对照产品设计）：
 * - 自定义音源：LX .js 脚本，从链接导入 / 从文件导入（.js）
 * - LX 源列表：导入后在列表里勾选一个启用
 * - 搜索源：聚合 / 网易云 / QQ / 酷我 / 阿哔 / 酷狗 / 汽水 单选
 */
@Composable
fun MusicEcosystemSheet(
    onDismiss: () -> Unit,
    onSourcesChanged: () -> Unit = {},
) {
    MaterialTheme(colorScheme = musicColorScheme(LocalThemeDark.current)) {
        MochiMaterialTheme(useMochiControls = true) {
            MusicEcosystemSheetContent(onDismiss, onSourcesChanged)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MusicEcosystemSheetContent(
    onDismiss: () -> Unit,
    onSourcesChanged: () -> Unit = {},
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var lxSources by remember { mutableStateOf(MusicSourceStore.lxSources(context)) }
    var activeLxId by remember { mutableStateOf(MusicSourceStore.activeLxSourceId(context)) }
    var searchPlatform by remember { mutableStateOf(MusicSourceStore.searchPlatform(context)) }
    var importResult by remember { mutableStateOf<String?>(null) }
    var showUrlDialog by remember { mutableStateOf(false) }
    var showPasteDialog by remember { mutableStateOf(false) }
    var pastedScript by remember { mutableStateOf("") }
    var urlText by remember { mutableStateOf("") }
    var importingUrl by remember { mutableStateOf(false) }
    var deleteTarget by remember { mutableStateOf<LxJsSource?>(null) }
    // R109：音源改从云端清单+实时下载，脚本不再随包内置；获取中状态按 id 区分。
    var installingCloudId by remember { mutableStateOf<String?>(null) }
    // R121：列表按收录日期倒序（新→旧），清单里的书写顺序不再决定谁先出现
    var cloudSources by remember { mutableStateOf(MusicCloudSources.sortedByDate(MusicCloudSources.FALLBACK)) }
    var cloudFromRemote by remember { mutableStateOf(false) }
    var cloudNote by remember { mutableStateOf<String?>(null) }
    var cloudLoading by remember { mutableStateOf(false) }
    // R114：清单可观测性——命中的线路、清单自述更新时间、本地读取时刻；以及串行「更新全部」状态
    var cloudCatalog by remember { mutableStateOf<MusicCloudCatalog?>(null) }
    var updatingAll by remember { mutableStateOf(false) }
    var cloudDeleteTarget by remember { mutableStateOf<MusicCloudSource?>(null) }
    // R112：音源自检（真跑一遍搜索 + 取链，用固定样例曲）
    var checkingCloudId by remember { mutableStateOf<String?>(null) }
    var checkingAll by remember { mutableStateOf(false) }
    var checkingLocalId by remember { mutableStateOf<String?>(null) }
    var checkingLocalAll by remember { mutableStateOf(false) }
    var cloudListExpanded by remember { mutableStateOf(false) }
    var selfCheckLines by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    // 打开面板时补齐「上次自检」摘要（来源列表变化则重读）
    androidx.compose.runtime.LaunchedEffect(lxSources) {
        selfCheckLines = lxSources.mapNotNull { src ->
            MusicSourceSelfCheck.lastLine(context, src.id)?.let { src.id to it }
        }.toMap()
    }
    var cloudLoaded by remember { mutableStateOf(false) }
    // R116：平台矩阵（每源 × 每平台真跑一次，请求量比「全部自检」大数倍，所以单独入口 + 显式进度）
    var matrixRunning by remember { mutableStateOf(false) }
    var matrixProgress by remember { mutableStateOf<String?>(null) }
    var matrixLines by remember { mutableStateOf<List<String>>(emptyList()) }
    var matrixOpen by remember { mutableStateOf(false) }
    // R117：矩阵结论 → 每平台首选源；学到的结果落进 MusicSourcePreference，播放侧同平台内按它排序
    var pickLines by remember { mutableStateOf<List<String>>(emptyList()) }
    var prefLine by remember { mutableStateOf(MusicSourcePreference.summary(context)) }
    // R119：首选源被撤销后留下待重学标记；面板给一键重学，一次只测该平台
    var relearnTargets by remember { mutableStateOf(MusicSourcePreference.pendingRelearn(context)) }
    var relearning by remember { mutableStateOf<String?>(null) }

    fun applyCatalog(catalog: MusicCloudCatalog) {
        cloudCatalog = catalog
        // R121：进来就排好序：面板、更新全部、自检遍历都按同一份日期序走，避免三处各排一次还排得不一样
        cloudSources = MusicCloudSources.sortedByDate(catalog.sources)
        cloudFromRemote = catalog.fromRemote
        cloudNote = catalog.message
    }

    // 面板一打开就强制同步云端清单（清缓存 + 时间戳）：仓库新增条目立即显示，失败才退回兜底。
    LaunchedEffect(Unit) {
        cloudLoading = true
        applyCatalog(MusicCloudSources.refreshCatalog(context))
        cloudLoading = false
        cloudLoaded = true
    }
    var showLxDetail by remember { mutableStateOf(false) }

    fun refreshLx() {
        lxSources = MusicSourceStore.lxSources(context)
        activeLxId = MusicSourceStore.activeLxSourceId(context)
    }

    val fileLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                importResult = null
                MusicSourceStore.importLxSourceFile(context, uri).onSuccess { imported ->
                    imported.forEach { MusicSourceStore.upsertLxSource(context, it) }
                    refreshLx()
                    importResult = if (imported.size == 1) {
                        "成功导入「${imported.first().name}」${imported.first().version}"
                    } else {
                        "音源包导入完成：成功保存 ${imported.size} 个来源"
                    }
                    onSourcesChanged()
                }.onFailure { failure ->
                    importResult = failure.message ?: "导入失败，请确认文件格式"
                }
            }
        }
    }

    // B 模式：指定 .js 文件作为音源（记住文件 Uri，每次从文件实时读取，更新自动生效）
    val specifyFileLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                importResult = null
                val name = uri.lastPathSegment?.substringAfterLast('/') ?: "音源文件"
                val result = MusicSourceStore.specifyLxFile(context, uri, name)
                result.onSuccess { src ->
                    lxSources = MusicSourceStore.lxSources(context)
                    activeLxId = MusicSourceStore.activeLxSourceId(context)
                    importResult = "已指定音源文件：${src.name}（${name}），文件更新后自动生效"
                    onSourcesChanged()
                }.onFailure { e ->
                    importResult = "指定文件失败：${e.message ?: "无法读取文件"}"
                }
            }
        }
    }

    ModalBottomSheet(
        shape = musicSheetShape(),
        containerColor = musicSheetCanvasColor(),
        contentColor = MaterialTheme.colorScheme.onSurface,
        onDismissRequest = onDismiss
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .imePadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 40.dp)
        ) {
            Surface(
                shape = ecoOuterShape(),
                color = musicSheetCardColor(),
                border = ecoCardBorder(),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(Modifier.fillMaxWidth().padding(18.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(44.dp).clip(RoundedCornerShape(15.dp)).background(MaterialTheme.colorScheme.primary.copy(alpha = 0.13f)), contentAlignment = Alignment.Center) {
                            Icon(Icons.Default.MusicNote, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(25.dp))
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text("音源工作台", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, fontFamily = musicUiDisplayFamily())
                            Text("自定义 · 多源并发 · 自动回退", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        SourceMetric(value = lxSources.size.toString(), label = "已导入", modifier = Modifier.weight(1f))
                        SourceMetric(value = lxSources.count { it.enabled }.toString(), label = "已启用", modifier = Modifier.weight(1f))
                        SourceMetric(value = if (activeLxId != null) "已设置" else "自动", label = "主音源", modifier = Modifier.weight(1f))
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(verticalAlignment = Alignment.Top) {
                        Icon(Icons.Default.VerifiedUser, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(17.dp))
                        Spacer(Modifier.width(7.dp))
                        Text("仅导入可信来源。音源是可执行脚本，可能发起网络请求；不要导入陌生人提供、来源不明的文件。", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            OutlinedButton(
                onClick = { showLxDetail = true },
                modifier = Modifier.fillMaxWidth().height(44.dp),
                shape = EcoPillShape,
            ) {
                Icon(Icons.Default.VerifiedUser, null, Modifier.size(17.dp))
                Spacer(Modifier.width(7.dp))
                Text(MusicLxText.CHECK + " · " + MusicLxText.LOGS, style = MaterialTheme.typography.labelLarge)
            }
            Spacer(Modifier.height(14.dp))
            // R109 云端音源：清单在云端、脚本实时下载（GitHub 加速 → 官方直连），不随包内置。
            EcosystemSectionCard {
                EcosystemSectionHeader(
                    icon = Icons.Default.Cloud,
                    title = "云端音源",
                    subtitle = "共 " + cloudSources.size + " 条 · " + (if (cloudFromRemote) "云端清单" else "兜底清单"),
                ) {
                    // R114：「刷新」= 强制刷新（清加速缓存 + raw 加时间戳 + GitHub API 优先），
                    // 和打开面板时的普通读取分开，避免用户想拿最新清单时被 CDN 旧副本挡住。
                    EcoActionPill(
                        text = if (cloudLoading) "同步中…" else "刷新",
                        enabled = !cloudLoading,
                        onClick = {
                            scope.launch {
                                cloudLoading = true
                                importResult = "正在实时同步云端清单（跳过 CDN 缓存）…"
                                val catalog = MusicCloudSources.refreshCatalog(context)
                                applyCatalog(catalog)
                                cloudLoading = false
                                cloudLoaded = true
                                importResult = "清单已刷新：" + MusicCloudSources.catalogLine(catalog)
                            }
                        },
                    )
                }
                Spacer(Modifier.height(10.dp))
                Surface(
                    shape = ecoItemShape(),
                    color = musicSheetCardColor(raised = true),
                    border = ecoCardBorder(),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            "脚本不随安装包内置：点一下从 GitHub 实时拉取最新版（先探活加速线路选最快的，失败再换下一条、最后官方直连），" +
                                MusicCloudSources.summary(lxSources, cloudSources),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        // 命中的线路 + 清单自述更新时间：判断「是不是拿到旧缓存」的唯一依据
                        cloudCatalog?.let { catalog ->
                            Text(
                                MusicCloudSources.catalogLine(catalog),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                            )
                        }
                        Text(
                            "更新判定：内容哈希优先（同版本号内容变了也会提示更新）；清单无哈希时退回版本号比较",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                        )
                        prefLine?.let { line ->
                            Text(
                                line + " · 播放时同平台内优先用它取链",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                            )
                        }
                    }
                }
                Spacer(Modifier.height(4.dp))
            }
            val installedClouds = cloudSources.mapNotNull { cloud ->
                MusicCloudSources.installedOf(lxSources, cloud)?.let { cloud to it }
            }
            val outdatedClouds = cloudSources.filter {
                // R120：内容哈希与版本号任一不符都要更新（同版本号也可能被作者原地改过）
                needsUpdate(MusicCloudSources.stateOf(lxSources, it))
            }
            // R118：首选源连续失败被自动撤销时，说清「为什么又不按首选走了」
            MusicSourcePreference.expiredNotes(context).forEach { note ->
                Text(
                    "首选已失效 · " + note + " · 跑一次平台矩阵可重新学习",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.error.copy(alpha = 0.85f),
                )
            }
            // R119：撤销过的平台给一键重学——只测该平台（1 源 × 1 平台），播放侧不自动发请求
            if (relearnTargets.isNotEmpty()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        "待重学：" + relearnTargets.joinToString(" · ") + "（只测该平台，不动其它结论）",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f),
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    EcoActionPill(
                        text = if (relearning != null) "重学中…" else "重学 " + relearnTargets.first(),
                        enabled = relearning == null && !matrixRunning && !checkingAll,
                        onClick = {
                            val target = relearnTargets.firstOrNull()
                            if (target == null) return@EcoActionPill
                            scope.launch {
                                relearning = target
                                val sources = installedClouds.map { it.second }
                                val outcomes = MusicSourceSelfCheck.runMatrix(
                                    context,
                                    sources,
                                    onProgress = { line -> matrixProgress = line },
                                    platforms = listOf(target),
                                )
                                val picks = MusicSourceSelfCheck.picks(outcomes)
                                    .filter { it.platformLabel == target }
                                if (picks.isNotEmpty()) MusicSourcePreference.record(context, picks)
                                MusicSourcePreference.clearRelearn(context, target)
                                relearnTargets = MusicSourcePreference.pendingRelearn(context)
                                prefLine = MusicSourcePreference.summary(context)
                                matrixProgress = null
                                importResult = "已重学 " + target + "：" +
                                    MusicSourceSelfCheck.summarizePicks(
                                        MusicSourceSelfCheck.picks(outcomes).filter { it.platformLabel == target },
                                    ).firstOrNull().orEmpty()
                                MusicLxStore.appendLog(
                                    context,
                                    if (outcomes.any { it.ok }) MusicLxText.LOGS_ALL else MusicLxText.LOGS_WARN,
                                    "自检",
                                    "重学 " + target + "：" + MusicSourceSelfCheck.summarizePicks(
                                        MusicSourceSelfCheck.picks(outcomes).filter { it.platformLabel == target },
                                    ).joinToString("；"),
                                )
                                relearning = null
                            }
                        },
                    )
                }
            }
            cloudNote?.let { note ->
                Text(note, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f))
            }
            // R115：签名没过（fail closed）时单独提示，避免被「暂不可用」一句话盖过去，让人以为只是网络问题
            cloudCatalog?.takeIf { !it.fromRemote && it.signatureNote.isNotBlank() }?.let { catalog ->
                Text(
                    "清单签名未通过（" + catalog.signatureNote + "）。为避免被替换成伪造清单，已用内置兜底清单；" +
                        "若你刚改过清单仓库，请重新执行 deploy/sign_catalog.sh 并上传 .sig。",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }
            if (installedClouds.isNotEmpty() || outdatedClouds.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    if (outdatedClouds.isNotEmpty()) {
                        EcoActionPill(
                            text = if (updatingAll) "更新中…" else "更新全部 " + outdatedClouds.size,
                            enabled = !updatingAll && !cloudLoading && installingCloudId == null,
                            onClick = {
                                scope.launch {
                                    updatingAll = true
                                    val targets = outdatedClouds
                                    var ok = 0
                                    val failures = mutableListOf<String>()
                                    val template = MusicCloudSources.probeTemplateFor(
                                        targets,
                                        title = "云端音源加速线路",
                                        subtitle = "更新 ${targets.size} 个音源前探测各加速地址延迟，自动选择最低延迟线路",
                                    )
                                    importResult = "正在更新 " + targets.size + " 个音源到清单版本（逐个下载，不等并发）…"
                                    targets.forEach { cloud ->
                                        installingCloudId = cloud.id
                                        MusicCloudSources.install(context, cloud, template)
                                            .onSuccess { ok++ }
                                            .onFailure { failures += cloud.displayName + "：" + (it.message ?: "失败") }
                                    }
                                    installingCloudId = null
                                    refreshLx()
                                    importResult = if (failures.isEmpty()) {
                                        "已更新 $ok 个音源到清单版本"
                                    } else {
                                        "更新完成：成功 $ok，失败 ${failures.size}（" +
                                            failures.take(2).joinToString("；") + "）"
                                    }
                                    updatingAll = false
                                    onSourcesChanged()
                                }
                            },
                        )
                    }
                    if (installedClouds.isNotEmpty()) {
                        EcoActionPill(
                            text = if (checkingAll) "自检中…" else "全部自检",
                            enabled = !checkingAll && checkingCloudId == null && !checkingLocalAll && checkingLocalId == null && !updatingAll,
                            onClick = {
                                scope.launch {
                                    checkingAll = true
                                    importResult = "正在自检 " + installedClouds.size + " 个已安装音源（搜索「" +
                                        MusicSourceSelfCheck.KEYWORD + "」并取链）…"
                                    val outcomes = mutableListOf<SelfCheckOutcome>()
                                    installedClouds.forEach { (cloud, src) ->
                                        checkingCloudId = cloud.id
                                        val outcome = MusicSourceSelfCheck.run(context, src)
                                        MusicSourceSelfCheck.record(context, outcome)
                                        outcomes += outcome
                                        selfCheckLines = selfCheckLines + (src.id to outcome.oneLine())
                                    }
                                    checkingCloudId = null
                                    val passed = outcomes.count { it.ok }
                                    MusicLxStore.appendLog(
                                        context,
                                        if (passed == outcomes.size) MusicLxText.LOGS_ALL else MusicLxText.LOGS_WARN,
                                        "自检",
                                        "全部自检：" + MusicSourceSelfCheck.summarize(outcomes),
                                    )
                                    importResult = "全部自检：" + MusicSourceSelfCheck.summarize(outcomes)
                                    checkingAll = false
                                }
                            },
                        )
                        EcoActionPill(
                            text = if (matrixRunning) "矩阵中…" else "平台矩阵",
                            enabled = !matrixRunning && !checkingAll && checkingCloudId == null &&
                                !updatingAll && installingCloudId == null,
                            onClick = {
                                scope.launch {
                                    matrixRunning = true
                                    matrixOpen = true
                                    val targets = installedClouds.map { it.second }
                                    matrixLines = emptyList()
                                    matrixProgress = "准备中…"
                                    val outcomes = MusicSourceSelfCheck.runMatrix(context, targets) { line ->
                                        matrixProgress = line
                                    }
                                    matrixProgress = null
                                    matrixLines = listOf(
                                        "矩阵：" + targets.size + " 源 × " +
                                            MusicSourceSelfCheck.PLATFORM_LABELS.size +
                                            " 平台，每格一次真实搜索 + 取链",
                                    ) + MusicSourceSelfCheck.summarizeByPlatform(outcomes)
                                    val picks = MusicSourceSelfCheck.picks(outcomes)
                                    pickLines = MusicSourceSelfCheck.summarizePicks(picks)
                                    MusicSourcePreference.record(context, picks)
                                    prefLine = MusicSourcePreference.summary(context)
                                    relearnTargets = MusicSourcePreference.pendingRelearn(context)
                                    matrixRunning = false
                                    MusicLxStore.appendLog(
                                        context,
                                        if (outcomes.any { it.ok }) MusicLxText.LOGS_ALL else MusicLxText.LOGS_WARN,
                                        "自检",
                                        MusicSourceSelfCheck.summarizeMatrix(outcomes, targets.size),
                                    )
                                }
                            },
                        )
                    }
                }
            }
            // 矩阵结果：每平台一行，失败原因压到一行能放下；再次点击按钮即重跑
            if (matrixOpen && (matrixRunning || matrixLines.isNotEmpty())) {
                Column(Modifier.fillMaxWidth().padding(top = 2.dp)) {
                    matrixProgress?.let { line ->
                        Text(
                            "平台矩阵：" + line,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                    matrixLines.forEach { line ->
                        Text(
                            line,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    pickLines.forEach { line ->
                        Text(
                            "首选 · " + line,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.9f),
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        EcoActionPill(
                            text = "收起矩阵",
                            enabled = !matrixRunning,
                            onClick = { matrixOpen = false; matrixLines = emptyList(); pickLines = emptyList() },
                        )
                        if (pickLines.isNotEmpty() || prefLine != null) {
                            EcoActionPill(
                                text = "清空首选",
                                enabled = !matrixRunning,
                                onClick = {
                                    MusicSourcePreference.clear(context)
                                    prefLine = null
                                    pickLines = emptyList()
                                    relearnTargets = emptyList()
                                    importResult = "已清空首选源偏好：播放时回到「同平台按到达顺序」"
                                },
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            val cloudCollapsedLimit = 3
            val cloudHasMore = cloudSources.size > cloudCollapsedLimit
            val visibleCloudSources = if (cloudListExpanded || !cloudHasMore) {
                cloudSources
            } else {
                // 收纳时优先保留本机已安装/可更新的条目，再补足列表顺序前几条，避免自己装过的源被折叠藏起来。
                val installedFirst = cloudSources.filter {
                    MusicCloudSources.stateOf(lxSources, it) != MusicCloudState.NOT_INSTALLED
                }
                (installedFirst + cloudSources).distinctBy { it.id }.take(cloudCollapsedLimit)
            }
            visibleCloudSources.forEach { cloud ->
                val installed = MusicCloudSources.installedOf(lxSources, cloud)
                val state = MusicCloudSources.stateOf(lxSources, cloud)
                val primaryLabel = when (state) {
                    MusicCloudState.NOT_INSTALLED -> "获取"
                    MusicCloudState.OUTDATED -> "更新到 v" + cloud.version
                    MusicCloudState.CONTENT_CHANGED -> "按内容更新"
                    MusicCloudState.INSTALLED -> "重新获取"
                    // 本机版本高于清单：不给「一键覆盖」，只给显式回滚，避免误点降级
                    MusicCloudState.LOCAL_NEWER -> null
                }
                CloudSourceCard(
                    name = cloud.displayName,
                    version = cloud.version,
                    platforms = cloud.platforms,
                    note = cloud.note,
                    meta = cloud.license + " · " + cloud.author + " · " +
                        (if (cloudFromRemote) "云端清单" else "兜底清单") +
                        " · " + MusicCloudSources.dateLabel(cloud) +
                        (cloud.sha256?.take(8)?.let { " · 校验 " + it } ?: " · 未声明校验值（只能比版本号）"),
                    risk = cloud.risk,
                    recommended = cloud.recommended,
                    state = state,
                    statusText = MusicCloudSources.statusLabel(
                        state,
                        installed?.version,
                        cloud.version,
                        installed?.let { MusicCloudSources.contentSha(it)?.take(8) },
                    ),
                    isInstalling = installingCloudId == cloud.id,
                    isChecking = checkingCloudId == cloud.id,
                    selfCheckText = installed?.let { selfCheckLines[it.id] },
                    primaryLabel = primaryLabel,
                    onPrimary = primaryLabel?.let {
                        {
                            scope.launch {
                                installingCloudId = cloud.id
                                importResult = null
                                MusicCloudSources.install(context, cloud)
                                    .onSuccess { src ->
                                        refreshLx()
                                        val active = MusicSourceStore.activeLxSourceId(context) == src.id
                                        importResult = if (active) {
                                            "已从云端获取「${src.name}」${src.version}，并设为主音源"
                                        } else {
                                            "已从云端获取「${src.name}」${src.version}；同时启用的音源已达上限，请在下方手动设为主音源"
                                        }
                                        onSourcesChanged()
                                    }
                                    .onFailure { e ->
                                        importResult = e.message ?: "云端获取失败"
                                    }
                                installingCloudId = null
                            }
                        }
                    },
                    onSelfCheck = installed?.let { src ->
                        {
                            if (!checkingAll && checkingCloudId == null && !checkingLocalAll && checkingLocalId == null) {
                                scope.launch {
                                    checkingCloudId = cloud.id
                                    try {
                                        importResult = "正在自检「" + cloud.displayName + "」：搜索「" + MusicSourceSelfCheck.KEYWORD + "」并取链…"
                                        val outcome = MusicSourceSelfCheck.run(context, src)
                                        importResult = outcome.oneLine()
                                        MusicSourceSelfCheck.record(context, outcome)
                                        selfCheckLines = selfCheckLines + (src.id to outcome.oneLine())
                                    } finally {
                                        checkingCloudId = null
                                    }
                                }
                            }
                        }
                    },
                    selfCheckEnabled = !checkingAll && checkingCloudId == null && !checkingLocalAll && checkingLocalId == null,
                    onSetActive = installed?.takeIf { it.id != activeLxId }?.let { src ->
                        {
                            if (MusicSourceStore.setActiveLxSource(context, src.id)) {
                                refreshLx()
                                importResult = "已将「${src.name}」设为主音源"
                                onSourcesChanged()
                            } else {
                                importResult = "同时启用的音源已达到 ${LxRuntime.MAX_ENGINES} 个上限，请先停用一个来源。"
                            }
                        }
                    },
                    onRollback = if (installed != null && MusicCloudSources.fallbackOf(cloud.id) != null) {
                        {
                            scope.launch {
                                installingCloudId = cloud.id
                                importResult = null
                                MusicCloudSources.rollbackToFallback(context, cloud)
                                    .onSuccess { src ->
                                        refreshLx()
                                        importResult = "已回滚「${src.name}」到内置兜底版本 ${src.version}"
                                        onSourcesChanged()
                                    }
                                    .onFailure { e ->
                                        importResult = e.message ?: "回滚失败"
                                    }
                                installingCloudId = null
                            }
                        }
                    } else {
                        null
                    },
                    onDelete = installed?.let {
                        { cloudDeleteTarget = cloud }
                    },
                )
                Spacer(Modifier.height(6.dp))
            }
            if (cloudHasMore) {
                Spacer(Modifier.height(8.dp))
                EcoActionPill(
                    text = if (cloudListExpanded) "收起云端音源（保留已安装 + 前 $cloudCollapsedLimit 条）"
                    else "展开全部云端音源（共 ${cloudSources.size} 条，已收纳 ${cloudSources.size - visibleCloudSources.size} 条）",
                    onClick = { cloudListExpanded = !cloudListExpanded },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            Spacer(Modifier.height(14.dp))
            EcosystemSectionCard {
                EcosystemSectionHeader(
                    icon = Icons.Default.FileOpen,
                    title = "添加自定义音源",
                    subtitle = "支持单个 .js、包含多个脚本的 ZIP、在线地址或直接粘贴脚本。",
                )
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    SourceImportAction(
                        title = "在线导入", detail = "URL / GitHub", icon = Icons.Default.Link,
                        modifier = Modifier.weight(1f), onClick = { showUrlDialog = true }
                    )
                    SourceImportAction(
                        title = "本地导入", detail = ".js / .zip", icon = Icons.Default.FileOpen,
                        modifier = Modifier.weight(1f), onClick = { fileLauncher.launch(arrayOf("text/javascript", "application/javascript", "application/x-javascript", "text/plain", "application/zip", "application/x-zip-compressed")) }
                    )
                }
                Spacer(Modifier.height(8.dp))
                OutlinedButton(
                    onClick = { showPasteDialog = true },
                    modifier = Modifier.fillMaxWidth().height(44.dp),
                    shape = EcoPillShape,
                ) {
                    Icon(Icons.Default.Code, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("粘贴音源脚本")
                }
                Spacer(Modifier.height(8.dp))
                OutlinedButton(
                    onClick = { specifyFileLauncher.launch(arrayOf("text/javascript", "application/javascript", "application/x-javascript", "text/plain")) },
                    modifier = Modifier.fillMaxWidth().height(42.dp),
                    shape = EcoPillShape,
                ) {
                    Icon(Icons.Default.FileOpen, null, Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("指定 .js 文件（文件变更后重读）", style = MaterialTheme.typography.labelMedium)
                }
            }

            importResult?.let { msg ->
                Spacer(Modifier.height(10.dp))
                EcoStatusBanner(msg)
            }

            Spacer(Modifier.height(14.dp))
            EcosystemSectionCard {
                EcosystemSectionHeader(
                    icon = Icons.Default.MusicNote,
                    title = "我的音源",
                    subtitle = "最多同时启用 ${LxRuntime.MAX_ENGINES} 个音源并发取链，主源优先，失败自动回退",
                ) {
                if (lxSources.isNotEmpty()) {
                    EcoActionPill(
                        text = if (checkingLocalAll) "检测中…" else "检测全部",
                        enabled = !checkingLocalAll && checkingLocalId == null && !checkingAll && checkingCloudId == null &&
                            !updatingAll && installingCloudId == null && !matrixRunning,
                        onClick = {
                            if (!checkingLocalAll && checkingLocalId == null && !checkingAll && checkingCloudId == null) {
                                scope.launch {
                                    checkingLocalAll = true
                                    try {
                                        val snapshot = lxSources
                                        importResult = "正在检测我的 ${snapshot.size} 个音源（搜索「${MusicSourceSelfCheck.KEYWORD}」并取链）…"
                                        val outcomes = mutableListOf<SelfCheckOutcome>()
                                        snapshot.forEach { src ->
                                            checkingLocalId = src.id
                                            val outcome = MusicSourceSelfCheck.run(context, src)
                                            MusicSourceSelfCheck.record(context, outcome)
                                            outcomes += outcome
                                            selfCheckLines = selfCheckLines + (src.id to outcome.oneLine())
                                        }
                                        importResult = "我的音源检测：" + MusicSourceSelfCheck.summarize(outcomes)
                                        MusicLxStore.appendLog(
                                            context,
                                            if (outcomes.all { it.ok }) MusicLxText.LOGS_ALL else MusicLxText.LOGS_WARN,
                                            "自检",
                                            "我的音源全部检测：" + MusicSourceSelfCheck.summarize(outcomes),
                                        )
                                    } finally {
                                        checkingLocalId = null
                                        checkingLocalAll = false
                                    }
                                }
                            }
                        },
                    )
                }
                }
                Spacer(Modifier.height(10.dp))
                if (lxSources.isEmpty()) {
                Box(Modifier.fillMaxWidth().padding(vertical = 24.dp), contentAlignment = Alignment.Center) {
                    Text("暂无音源；可导入 .js、ZIP 源包、GitHub 文件或粘贴脚本", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                }
            } else {
                lxSources.forEach { source ->
                    LxSourceRow(
                        source = source,
                        isActive = source.id == activeLxId,
                        isEnabled = source.enabled,
                        selfCheckText = selfCheckLines[source.id],
                        isChecking = checkingLocalId == source.id,
                        selfCheckEnabled = !checkingLocalAll && checkingLocalId == null && !checkingAll && checkingCloudId == null,
                        onSelfCheck = {
                            if (checkingLocalId == null && !checkingLocalAll && !checkingAll && checkingCloudId == null) {
                                scope.launch {
                                    checkingLocalId = source.id
                                    try {
                                        importResult = "正在检测「${source.name}」：搜索「${MusicSourceSelfCheck.KEYWORD}」并取链…"
                                        val outcome = MusicSourceSelfCheck.run(context, source)
                                        MusicSourceSelfCheck.record(context, outcome)
                                        selfCheckLines = selfCheckLines + (source.id to outcome.oneLine())
                                        importResult = "${source.name}：" + outcome.oneLine()
                                        MusicLxStore.appendLog(
                                            context,
                                            if (outcome.ok) MusicLxText.LOGS_ALL else MusicLxText.LOGS_WARN,
                                            "自检",
                                            "我的音源「${source.name}」：" + outcome.oneLine(),
                                        )
                                    } finally {
                                        checkingLocalId = null
                                    }
                                }
                            }
                        },
                        onToggle = {
                            val enabledCount = lxSources.count { it.enabled }
                            if (!source.enabled && enabledCount >= LxRuntime.MAX_ENGINES) {
                                importResult = "为保证并发取链稳定，最多同时启用 ${LxRuntime.MAX_ENGINES} 个音源。请先停用一个来源。"
                            } else {
                                MusicSourceStore.toggleLxSource(context, source.id)
                                refreshLx()
                                onSourcesChanged()
                            }
                        },
                        onDelete = { deleteTarget = source },
                        onSetActive = {
                            if (MusicSourceStore.setActiveLxSource(context, source.id)) {
                                refreshLx()
                                importResult = "已将「${source.name}」设为主音源"
                                onSourcesChanged()
                            } else {
                                importResult = "同时启用的音源已达到 ${LxRuntime.MAX_ENGINES} 个上限，请先停用一个来源。"
                            }
                        },
                    )
                    Spacer(Modifier.height(6.dp))
                }
                }
            }

            Spacer(Modifier.height(14.dp))
            // ── 搜索源：聚合 + 6 平台 ──────────────────────────
            EcosystemSectionCard {
                EcosystemSectionHeader(
                    icon = Icons.Default.Search,
                    title = "搜索源",
                    subtitle = if (activeLxId != null) {
                        "当前已启用脚本音源：优先使用所选平台对应的脚本源；脚本不支持时自动回退平台原生搜索"
                    } else {
                        "选择搜索时使用的音乐平台；聚合搜索一次覆盖多个平台"
                    },
                )
                Spacer(Modifier.height(10.dp))
                MusicSourceStore.SearchPlatform.entries.forEach { platform ->
                    val selected = searchPlatform == platform
                    Surface(
                        onClick = {
                            searchPlatform = platform
                            MusicSourceStore.setSearchPlatform(context, platform)
                            onSourcesChanged()
                        },
                        shape = ecoItemShape(),
                        color = if (selected) musicSheetCardColor(raised = true) else musicSheetCardColor(),
                        border = if (selected) BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.42f))
                        else ecoCardBorder(),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
                        ) {
                            Icon(
                                if (selected) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                                null,
                                modifier = Modifier.size(20.dp),
                                tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(
                                    platform.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                )
                                Text(platform.hint, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            if (selected) {
                                Surface(shape = EcoPillShape, color = MaterialTheme.colorScheme.primary.copy(alpha = 0.13f)) {
                                    Text(
                                        "当前",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                    )
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                }

            val platformAbility = when (searchPlatform) {
                MusicSourceStore.SearchPlatform.AGGREGATE ->
                    "并发搜索网易云 / QQ / 酷狗 / 酷我 / 咪咕，按同曲合并结果；歌单广场、专辑/歌手目录仍以网易云为主。"
                MusicSourceStore.SearchPlatform.NETEASE ->
                    "单曲 / 专辑 / 歌手 / 歌单搜索；官方榜单、歌单广场、每日推荐完整可用。"
                MusicSourceStore.SearchPlatform.QQ,
                MusicSourceStore.SearchPlatform.KUGOU,
                MusicSourceStore.SearchPlatform.KUWO ->
                    "单曲搜索 + 本平台榜单；专辑 / 歌手 / 歌单目录未接入。播放优先本平台直链。"
                MusicSourceStore.SearchPlatform.MIGU ->
                    "单曲搜索（20 条/页，最多 100 条）+ 本平台榜单；公开取链受咪咕限制，播放会自动做同曲跨平台匹配，播放器标注实际音源。"
                MusicSourceStore.SearchPlatform.BILIBILI,
                MusicSourceStore.SearchPlatform.QISHUI ->
                    "仅账号歌单；公开搜索 / 榜单尚未接入，不使用其它平台内容冒充。"
            }
                Surface(
                    shape = ecoItemShape(),
                    color = musicSheetCardColor(raised = true),
                    border = ecoCardBorder(),
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                ) {
                    Column(Modifier.padding(12.dp)) {
                        Text(
                            "当前平台能力",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            platformAbility,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            Spacer(Modifier.height(16.dp))
            Button(
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth().height(46.dp),
                shape = EcoPillShape,
            ) { Text("完成", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold) }
        }
    }

    // ── 从链接导入对话框 ──────────────────────────────────────
    if (showUrlDialog) {
        AlertDialog(
            shape = musicDialogShape(),
            containerColor = MaterialTheme.colorScheme.surface,
            tonalElevation = 0.dp,
            onDismissRequest = { if (!importingUrl) showUrlDialog = false },
            title = { Text("从链接导入") },
            text = {
                Column {
                    Text("支持 .js 直链、GitHub raw 链接，也会尝试识别 GitHub 文件页。单脚本最大 1 MB；导入前会校验格式。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(8.dp))
                    MochiTextField(
                        value = urlText,
                        onValueChange = { urlText = it },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = "https://example.com/lx-source.js",
                        singleLine = true,
                    )
                    if (importingUrl) {
                        Spacer(Modifier.height(10.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                            Spacer(Modifier.width(10.dp))
                            Text("正在拉取脚本…", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    importResult?.let { msg ->
                        if (msg.startsWith("成功")) {
                            Spacer(Modifier.height(8.dp))
                            Text(msg, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = urlText.isNotBlank() && !importingUrl,
                    onClick = {
                        importingUrl = true
                        importResult = null
                        val rawUrl = urlText.trim()
                        scope.launch {
                            try {
                                val probeUrl = runCatching {
                                    MusicSourceStore.normalizeLxScriptUrl(
                                        java.net.URL(MusicSourceStore.encodeUrlForRequest(rawUrl))
                                    ).toString()
                                }.getOrNull()
                                val preferred = if (probeUrl != null && GithubAccel.isAccelerable(probeUrl)) {
                                    GithubAccelProbeHub.probeWithDialog(
                                        rawUrl = probeUrl,
                                        title = "音乐源加速线路",
                                        subtitle = "导入音源脚本前先探测各加速地址延迟，自动选择最低延迟线路",
                                        actionHint = "即将开始导入音源脚本；如需中止请点右侧「取消」。",
                                    ).map { it.url }
                                } else {
                                    emptyList()
                                }
                                val result = MusicSourceStore.fetchUrlText(rawUrl, preferred)
                                if (result.text.isNullOrBlank()) {
                                    importResult = result.error ?: "拉取失败，请检查 URL 或网络"
                                } else {
                                    val parsed = MusicSourceStore.parseLxJs(result.text, rawUrl)
                                    if (parsed == null) {
                                        importResult = "未识别到音源脚本内容"
                                    } else {
                                        MusicSourceStore.upsertLxSource(context, parsed)
                                        refreshLx()
                                        importResult = "成功导入「${parsed.name}」${parsed.version}"
                                        onSourcesChanged()
                                    }
                                }
                            } catch (cancelled: CancellationException) {
                                throw cancelled
                            } catch (cancelled: GithubAccelProbeCancelledException) {
                                importResult = "已取消导入音源"
                            } catch (failure: Exception) {
                                importResult = "拉取失败：${failure.message.orEmpty().take(80)}"
                            } finally {
                                importingUrl = false
                            }
                        }
                    }
                ) { Text("导入") }
            },
            dismissButton = { TextButton(onClick = { if (!importingUrl) { showUrlDialog = false; urlText = "" } }) { Text("取消") } }
        )
    }

    if (showPasteDialog) {
        AlertDialog(
            shape = musicDialogShape(),
            containerColor = MaterialTheme.colorScheme.surface,
            tonalElevation = 0.dp,
            onDismissRequest = { showPasteDialog = false },
            title = { Text("粘贴音源脚本") },
            text = {
                Column {
                    Text("粘贴完整的脚本音源 JavaScript。导入后可在列表里单独启用或设为主源。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(10.dp))
                    MochiTextField(
                        value = pastedScript,
                        onValueChange = { pastedScript = it.take(1_000_000) },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = "/** @name 我的音源 */\nconst { EVENT_NAMES, ... } = window.lx",
                        singleLine = false,
                        maxLines = 10,
                        supportingText = "${pastedScript.length} / 1,000,000 字符",
                    )
                    Spacer(Modifier.height(8.dp))
                    Text("安全提醒：只使用你信任的脚本；脚本可能执行网络请求。", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
                }
            },
            confirmButton = {
                Button(
                    enabled = pastedScript.isNotBlank(),
                    onClick = {
                        val parsed = MusicSourceStore.parseLxJs(pastedScript)
                        if (parsed == null) {
                            importResult = "未识别到有效脚本音源结构；请确认脚本内容完整。"
                        } else {
                            MusicSourceStore.upsertLxSource(context, parsed)
                            refreshLx()
                            importResult = "成功导入「${parsed.name}」${parsed.version}"
                            pastedScript = ""
                            showPasteDialog = false
                            onSourcesChanged()
                        }
                    }
                ) { Text("校验并导入") }
            },
            dismissButton = { TextButton(onClick = { showPasteDialog = false }) { Text("取消") } },
        )
    }

    // ── 删除确认 ──────────────────────────────────────────────
    deleteTarget?.let { target ->
        AlertDialog(
            shape = musicDialogShape(),
            containerColor = MaterialTheme.colorScheme.surface,
            tonalElevation = 0.dp,
            onDismissRequest = { deleteTarget = null },
            title = { Text("删除音源") },
            text = { Text("确定删除「${target.name}」吗？删除后需重新导入才能恢复。") },
            confirmButton = {
                TextButton(onClick = {
                    MusicSourceStore.removeLxSource(context, target.id)
                    refreshLx()
                    onSourcesChanged()
                    deleteTarget = null
                }) { Text("删除", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { deleteTarget = null }) { Text("取消") } }
        )
    }

    // ── 云端音源：只删本地脚本（R114）────────────────────────────
    // 与下方「删除音源」区分口径：删本地不改云端清单，下次还能一键重新获取，
    // 所以确认文案要写清「不是从清单里移除」，否则用户会以为清单被改了。
    cloudDeleteTarget?.let { target ->
        AlertDialog(
            shape = musicDialogShape(),
            containerColor = MaterialTheme.colorScheme.surface,
            tonalElevation = 0.dp,
            onDismissRequest = { cloudDeleteTarget = null },
            title = { Text("删除本地脚本") },
            text = {
                Text(
                    "将从本机删除「${target.displayName}」的脚本，不会改动云端清单。" +
                        "之后仍可点卡片重新获取，也可立即用「回滚到兜底」换成内置版本。"
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    MusicCloudSources.removeInstalled(context, target)
                    refreshLx()
                    importResult = "已删除本地脚本「${target.displayName}」（云端清单未改动）"
                    cloudDeleteTarget = null
                    onSourcesChanged()
                }) { Text("删除", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { cloudDeleteTarget = null }) { Text("取消") } }
        )
    }

    if (showLxDetail) {
        MusicLxSheet(onDismiss = { showLxDetail = false })
    }
}

private val EcoPillShape = RoundedCornerShape(50)

@Composable
private fun ecoOuterShape() = musicSurfaceShape()

@Composable
private fun ecoItemShape() = musicSurfaceShape()

@Composable
private fun ecoCardBorder(): BorderStroke? =
    musicSheetCardBorderColor()?.let { BorderStroke(1.dp, it) }

/** 音源工作台统一的分区外卡片：跟随音乐主题（暖纸纸卡 / 玻璃与 iOS 实色分组卡 / 原生表面卡）。 */
@Composable
private fun EcosystemSectionCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = ecoOuterShape(),
        color = musicSheetCardColor(),
        border = ecoCardBorder(),
    ) {
        Column(Modifier.fillMaxWidth().padding(14.dp), content = content)
    }
}

/** 分区标题：统一图标底座、字号与副标题。 */
@Composable
private fun EcosystemSectionHeader(
    icon: ImageVector,
    title: String,
    subtitle: String? = null,
    trailing: @Composable RowScope.() -> Unit = {},
) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier.size(34.dp).clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(19.dp))
        }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, fontFamily = musicUiDisplayFamily())
            if (!subtitle.isNullOrBlank()) {
                Text(
                    subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        trailing()
    }
}

/** 统一的胶囊操作按钮（分区刷新、检测、展开收起等）。 */
@Composable
private fun EcoActionPill(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    danger: Boolean = false,
) {
    val accent = if (danger) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
    Surface(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.height(44.dp),
        shape = EcoPillShape,
        color = accent.copy(alpha = if (enabled) 0.12f else 0.05f),
        contentColor = accent.copy(alpha = if (enabled) 1f else 0.45f),
        border = BorderStroke(1.dp, accent.copy(alpha = if (enabled) 0.18f else 0.08f)),
    ) {
        Box(Modifier.padding(horizontal = 12.dp), contentAlignment = Alignment.Center) {
            Text(text, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, maxLines = 1)
        }
    }
}

private fun importMessageIsNegative(message: String): Boolean {
    val text = message.trim()
    return text.contains("失败") || text.contains("未通过") || text.contains("未识别") || text.contains("不支持") ||
        text.contains("已达到") || text.startsWith("同时启用") || text.startsWith("为保证") ||
        text.startsWith("云端获取") || text.startsWith("回滚")
}

/** 导入/检测/刷新结果统一为卡片内状态条，不再出现散落红字或黑字。 */
@Composable
private fun EcoStatusBanner(message: String) {
    val negative = importMessageIsNegative(message)
    val accent = if (negative) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = ecoItemShape(),
        color = accent.copy(alpha = 0.10f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.22f)),
    ) {
        Row(Modifier.padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.Top) {
            Icon(
                if (negative) Icons.Default.VerifiedUser else Icons.Default.CheckCircle,
                null,
                tint = accent,
                modifier = Modifier.size(16.dp),
            )
            Spacer(Modifier.width(8.dp))
            Text(message, style = MaterialTheme.typography.labelSmall, color = accent, fontWeight = FontWeight.Medium)
        }
    }
}

@Composable
private fun CloudSourceCard(
    name: String,
    version: String,
    platforms: String,
    note: String,
    meta: String,
    /** R121：清单声明的风险标注（混淆/许可未声明等），空串表示没有已知问题。 */
    risk: String = "",
    recommended: Boolean,
    state: MusicCloudState,
    statusText: String,
    isInstalling: Boolean,
    isChecking: Boolean = false,
    selfCheckText: String? = null,
    /** 主按钮文案（获取 / 更新到 vX / 重新获取）；为 null 表示这条不给「一键覆盖」。 */
    primaryLabel: String? = null,
    onPrimary: (() -> Unit)? = null,
    onSelfCheck: (() -> Unit)? = null,
    selfCheckEnabled: Boolean = true,
    onSetActive: (() -> Unit)? = null,
    onRollback: (() -> Unit)? = null,
    onDelete: (() -> Unit)? = null,
) {
    val installed = state != MusicCloudState.NOT_INSTALLED
    val busy = isInstalling || isChecking
    // R114：动作从右侧竖排改到底部横排。三个按钮竖排会把卡片撑到近 3 行高，
    // 横排一行的宽度更稳，新增「回滚 / 删除」也不会把状态文字挤成省略号。
    val actions = buildList {
        primaryLabel?.let { label -> onPrimary?.let { add(label to it) } }
        if (selfCheckEnabled) onSelfCheck?.let { add("自检" to it) }
        onSetActive?.let { add("设为主源" to it) }
        onRollback?.let { add("回滚到兜底" to it) }
        onDelete?.let { add("删除" to it) }
    }
    Surface(
        shape = ecoItemShape(),
        color = musicSheetCardColor(raised = installed),
        border = if (installed && musicSheetCardBorderColor() == null) {
            BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.32f))
        } else ecoCardBorder(),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = !busy && onPrimary != null) { onPrimary?.invoke() },
    ) {
        Column(Modifier.fillMaxWidth().padding(start = 13.dp, end = 13.dp, top = 13.dp, bottom = if (actions.isEmpty()) 13.dp else 4.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(40.dp).clip(RoundedCornerShape(13.dp))
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        if (installed) Icons.Default.CheckCircle else Icons.Default.Cloud,
                        null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp),
                    )
                }
                Spacer(Modifier.width(11.dp))
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            name,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        if (recommended) {
                            Spacer(Modifier.width(6.dp))
                            Text(
                                "推荐",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier
                                    .clip(EcoPillShape)
                                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.13f))
                                    .padding(horizontal = 7.dp, vertical = 2.dp),
                            )
                        }
                        Spacer(Modifier.width(6.dp))
                        Text("v" + version, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Text(
                        platforms,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        note,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        meta,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                    )
                    Text(
                        statusText,
                        style = MaterialTheme.typography.labelSmall,
                        color = when (state) {
                            MusicCloudState.LOCAL_NEWER -> MaterialTheme.colorScheme.tertiary
                            // R120：同版本号但内容已变，用 tertiary 提醒「看起来一样其实不一样」
                            MusicCloudState.CONTENT_CHANGED -> MaterialTheme.colorScheme.tertiary
                            else -> MaterialTheme.colorScheme.primary
                        },
                        fontWeight = FontWeight.SemiBold,
                    )
                    // R121：风险标注放在状态行上方（红字）：勾选/获取之前就该看到，不能埋在 note 里
                    if (risk.isNotBlank()) {
                        Text(
                            risk,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.error,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    selfCheckText?.let { line ->
                        Text(
                            line,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.9f),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                if (busy) {
                    Spacer(Modifier.width(8.dp))
                    CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                }
            }
            if (actions.isNotEmpty()) {
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    actions.forEach { (label, action) ->
                        EcoActionPill(
                            text = if (busy && label == primaryLabel) "处理中…" else label,
                            enabled = !busy,
                            danger = label == "删除",
                            onClick = action,
                            modifier = Modifier.height(32.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LxSourceRow(
    source: LxJsSource,
    isActive: Boolean,
    isEnabled: Boolean,
    selfCheckText: String? = null,
    isChecking: Boolean = false,
    selfCheckEnabled: Boolean = true,
    onSelfCheck: (() -> Unit)? = null,
    onToggle: () -> Unit,
    onDelete: () -> Unit,
    onSetActive: () -> Unit,
) {
    val showActions = onSelfCheck != null || (!isActive && isEnabled)
    Surface(
        shape = ecoItemShape(),
        color = musicSheetCardColor(raised = isEnabled),
        border = if (isEnabled && musicSheetCardBorderColor() == null) {
            BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.32f))
        } else ecoCardBorder(),
        modifier = Modifier.fillMaxWidth().clickable(onClick = onToggle),
    ) {
        Column(Modifier.fillMaxWidth().padding(start = 10.dp, end = 10.dp, top = 8.dp, bottom = if (showActions) 8.dp else 10.dp)) {
            Row(verticalAlignment = Alignment.Top) {
                com.toolbox.allinone.ui.theme.QfCheckbox(
                    checked = isEnabled,
                    onCheckedChange = { onToggle() },
                )
                Spacer(Modifier.width(4.dp))
                Column(Modifier.weight(1f).padding(top = 3.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            source.name,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        Spacer(Modifier.width(6.dp))
                        val badgeText = when {
                            isActive -> "主源"
                            isEnabled -> "已启用"
                            else -> "停用"
                        }
                        val badgeColor = when {
                            isActive -> MaterialTheme.colorScheme.tertiaryContainer
                            isEnabled -> MaterialTheme.colorScheme.primary.copy(alpha = 0.13f)
                            else -> MaterialTheme.colorScheme.surfaceVariant
                        }
                        val badgeTextColor = when {
                            isActive -> MaterialTheme.colorScheme.onTertiaryContainer
                            isEnabled -> MaterialTheme.colorScheme.primary
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        }
                        Surface(shape = EcoPillShape, color = badgeColor) {
                            Text(
                                badgeText,
                                style = MaterialTheme.typography.labelSmall,
                                color = badgeTextColor,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                            )
                        }
                        if (source.tag.isNotBlank()) {
                            Spacer(Modifier.width(5.dp))
                            Surface(shape = EcoPillShape, color = musicSheetCardColor(raised = true)) {
                                Text(
                                    source.tag,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(3.dp))
                    Text(
                        "${source.version} · ${source.author} · ${if (source.fileUri.isNullOrBlank()) "脚本源" else "文件源（自动更新）"}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (!selfCheckText.isNullOrBlank()) {
                        Spacer(Modifier.height(3.dp))
                        Text(
                            selfCheckText,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (selfCheckText.startsWith("上次自检：")) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                IconButton(onClick = onDelete, modifier = Modifier.size(44.dp)) {
                    Icon(
                        Icons.Default.Delete,
                        contentDescription = "删除音源",
                        modifier = Modifier.size(18.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                    )
                }
            }
            if (showActions) {
                Row(
                    Modifier.fillMaxWidth().padding(start = 42.dp, top = 4.dp).horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (onSelfCheck != null) {
                        EcoActionPill(
                            text = if (isChecking) "检测中…" else "检测是否可用",
                            enabled = !isChecking && selfCheckEnabled,
                            onClick = onSelfCheck,
                        )
                    }
                    if (!isActive && isEnabled) {
                        EcoActionPill(
                            text = "设为主源",
                            onClick = onSetActive,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SourceMetric(value: String, label: String, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = ecoItemShape(),
        color = musicSheetCardColor(raised = true),
        border = ecoCardBorder(),
    ) {
        Column(Modifier.padding(vertical = 9.dp, horizontal = 10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}


@Composable
private fun SourceImportAction(
    title: String,
    detail: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        modifier = modifier.height(82.dp),
        shape = ecoItemShape(),
        color = musicSheetCardColor(),
        border = ecoCardBorder(),
    ) {
        Row(Modifier.padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(38.dp).clip(RoundedCornerShape(13.dp)).background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)), contentAlignment = Alignment.Center) {
                Icon(icon, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
            }
            Spacer(Modifier.width(9.dp))
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(detail, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}
