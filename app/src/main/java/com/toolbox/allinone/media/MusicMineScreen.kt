package com.toolbox.allinone.media
import com.toolbox.allinone.ui.theme.LocalThemeDark
import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlaylistPlay
import androidx.compose.material.icons.filled.QueueMusic
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import com.toolbox.allinone.ui.theme.QfTextButton as TextButton
import ui.feice.mochi.basic.MochiTextField
import ui.feice.mochi.material3.MochiMaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import java.util.Locale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.toolbox.allinone.core.AppContainer
import com.toolbox.allinone.ui.QfRoutes
import com.toolbox.allinone.ui.QfTypedRoute
import com.toolbox.allinone.ui.navigateTyped

/** 音乐模块个人信息（SharedPreferences 持久化） */
object MusicProfile {
    private const val PREFS = "music_profile"
    private const val KEY_NAME = "nickname"
    private const val KEY_SIGN = "signature"
    private const val KEY_ID = "user_id"

    fun nickname(context: Context): String =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_NAME, "音乐账号").orEmpty()

    fun setNickname(context: Context, name: String) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY_NAME, name).apply()
    }

    fun signature(context: Context): String =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_SIGN, "在音乐里遇见另一个自己").orEmpty()

    fun setSignature(context: Context, sign: String) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY_SIGN, sign).apply()
    }

    fun userId(context: Context): String {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        var id = prefs.getString(KEY_ID, null)
        if (id.isNullOrBlank()) {
            id = "QF" + (100000 + (System.currentTimeMillis() % 900000)).toString()
            prefs.edit().putString(KEY_ID, id).apply()
        }
        return id
    }
}

/** 音乐我的页：个人信息 + 数据统计 + 功能入口 + 设置项 */
@Composable
fun MusicMineScreen(
    navController: NavController,
    container: AppContainer,
    onOpenEcosystem: () -> Unit,
    onOpenFavorites: () -> Unit = {},
    onOpenLocal: () -> Unit = {},
) {
    MochiMaterialTheme(useMochiControls = true) {
        MusicMineScreenContent(navController, container, onOpenEcosystem, onOpenFavorites, onOpenLocal)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MusicMineScreenContent(
    navController: NavController,
    container: AppContainer,
    onOpenEcosystem: () -> Unit,
    onOpenFavorites: () -> Unit = {},
    onOpenLocal: () -> Unit = {},
) {
    val context = LocalContext.current
    var nickname by remember { mutableStateOf(MusicProfile.nickname(context)) }
    var signature by remember { mutableStateOf(MusicProfile.signature(context)) }
    var userId by remember { mutableStateOf(MusicProfile.userId(context)) }
    var favorites by remember { mutableStateOf(MusicFavorites.load(context).size) }
    var playlists by remember { mutableStateOf(LocalPlaylistRepository(context).all().size) }
    var showEditProfile by remember { mutableStateOf(false) }
    var showTasteSheet by remember { mutableStateOf(false) }
    var showFeedbackSheet by remember { mutableStateOf(false) }
    var feedbackRecords by remember { mutableStateOf(MusicFeedbackStore.load(context)) }
    var tasteSettings by remember { mutableStateOf(MusicTasteStore.load(context)) }
    val tasteCandidates = remember {
        MusicTasteRules.candidateArtists(
            history = PlayHistory.load(context),
            library = emptyList(),
            favorites = MusicFavorites.load(context),
        )
    }
    var editName by remember { mutableStateOf("") }
    var editSign by remember { mutableStateOf("") }
    var showAbout by remember { mutableStateOf(false) }
    var showMeloXLicense by remember { mutableStateOf(false) }
    val meloXLicenseText = remember(context) {
        runCatching { context.assets.open("licenses/MeloX-GPL-3.0.txt").bufferedReader().use { it.readText() } }
            .getOrElse { "GPL-3.0 许可证文本暂时不可用。请查看应用源码中的 licenses/MeloX-GPL-3.0.txt。" }
    }
    var showClearCache by remember { mutableStateOf(false) }
    var showCacheSettings by remember { mutableStateOf(false) }
    var showFocusSettings by remember { mutableStateOf(false) }
    var showTheme by remember { mutableStateOf(false) }
    var showLog by remember { mutableStateOf(false) }
    var showDiagnostics by remember { mutableStateOf(false) }
    var showPlatformAccounts by remember { mutableStateOf(false) }
    var accountTarget by remember { mutableStateOf<MusicAccountPlatform?>(null) }
    var accountRefreshTick by remember { mutableStateOf(0) }
    val loggedInPlatforms = remember(accountRefreshTick) {
        MusicAccountPlatform.entries.filter { MusicAccountRepository.isLoggedIn(context, it) }
    }
    val accountProfiles = remember(accountRefreshTick) {
        loggedInPlatforms.mapNotNull { platform ->
            MusicAccountRepository.cachedProfile(context, platform)?.let { platform to it }
        }.toMap()
    }
    var showReminders by remember { mutableStateOf(false) }
    var reminderCount by remember { mutableStateOf(MusicReminderStore.active(context).size) }
    var showImport by remember { mutableStateOf(false) }
    var showBackground by remember { mutableStateOf(false) }
    var showStatusLyrics by remember { mutableStateOf(false) }
    val downloadTasks by MusicDownloader.tasks.collectAsStateWithLifecycle()
    val sourceHealth = remember { MusicSourceHealthManager.summary(context).take(3) }
    // 本地歌曲数：异步统计 MediaStore（IO），避免主线程扫描大媒体库卡顿；统计中显示骨架态
    var localCount by remember { mutableStateOf<Int?>(null) }
    LaunchedEffect(Unit) {
        localCount = runCatching { scanAudioLibrary(context).size }.getOrNull()
    }
    val stats = listOf(
        Triple("收藏", favorites.toString(), Icons.Default.Favorite),
        Triple("歌单", playlists.toString(), Icons.Default.QueueMusic),
        Triple("本地", localCount?.toString() ?: "扫描中", Icons.Default.Headphones),
    )

    fun clearCache() {
        runCatching {
            // R93：音频缓存由 SimpleCache 管理，先按 key 安全移除，再清理其余临时目录（跳过 music_cache，避免绕过缓存索引删文件）
            container.media.clearMusicCache()
            context.cacheDir.listFiles()?.forEach { file ->
                if (file.name != "music_cache") file.deleteRecursively()
            }
            MusicUrlCache.clear(context)
            MusicLyricsCache.clear()
        }
        showClearCache = false
    }

    val historyCount = remember { PlayHistory.load(context).size }
    val activeDownloads = downloadTasks.count {
        it.status == MusicDownloader.Status.DOWNLOADING || it.status == MusicDownloader.Status.QUEUED
    }

    Scaffold(containerColor = Color.Transparent) { padding ->
        // 信息排版统一（v40）：四套音乐主题共用同一资料卡 → 三格统计 → 音源健康 → 两组入口结构，
        // 组件内部按当前主题切换纸面 / Material 配色与透明卡片样式。
        LazyColumn(
            Modifier.fillMaxSize().padding(padding),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(top = 116.dp, bottom = 200.dp)
        ) {
            item {
                MusicVoyageProfileHeader(
                    nickname = nickname,
                    signature = signature,
                    userId = userId,
                    onEdit = {
                        editName = nickname
                        editSign = signature
                        showEditProfile = true
                    },
                )
            }
            item {
                MusicMinePlatformAccountsCard(
                    loggedInPlatforms = loggedInPlatforms,
                    profiles = accountProfiles,
                    onOpenAll = { accountTarget = null; showPlatformAccounts = true },
                    onPlatformClick = { platform -> accountTarget = platform; showPlatformAccounts = true },
                )
            }
            item {
                MusicVoyageStatStrip(
                    stats = listOf(
                        MusicVoyageStat("收藏", favorites.toString(), Icons.Default.Favorite) { onOpenFavorites() },
                        MusicVoyageStat("歌单", playlists.toString(), Icons.Default.QueueMusic) {
                            navController.navigateTyped(QfTypedRoute.LocalPlaylists) { launchSingleTop = true }
                        },
                        MusicVoyageStat("本地", localCount?.toString() ?: "…", Icons.Default.Headphones) { onOpenLocal() },
                    )
                )
            }
            item { MusicSourceHealthCard(sourceHealth) }
            item {
                MusicVoyageEntryGroup(
                    kicker = "LIBRARY · 音乐功能",
                    title = "你的音乐",
                    entries = listOf(
                        MusicVoyageEntry("每日推荐", "依据收听偏好挑选今日歌曲", Icons.Default.AutoAwesome) {
                            navController.navigateTyped(QfTypedRoute.MusicDaily) { launchSingleTop = true }
                        },
                        MusicVoyageEntry("听歌识曲", "6 秒识别正在播放的歌，可直接播放结果", Icons.Default.Mic) {
                            navController.navigateTyped(QfTypedRoute.MusicRecognize) { launchSingleTop = true }
                        },
                        MusicVoyageEntry("听歌报告", "按周/月/年回顾听歌时长、歌手与时段分布", Icons.Default.AutoAwesome) {
                            navController.navigateTyped(QfTypedRoute.MusicReport) { launchSingleTop = true }
                        },
                        MusicVoyageEntry("我的歌单", "${playlists} 个本地歌单", Icons.Default.PlaylistPlay) {
                            navController.navigateTyped(QfTypedRoute.LocalPlaylists) { launchSingleTop = true }
                        },
                        MusicVoyageEntry(
                            MusicReminderText.TITLE,
                            if (reminderCount > 0) "已有 $reminderCount 个收听提醒" else "在歌单页设置一次或重复的收听提醒",
                            Icons.Default.Notifications,
                        ) { showReminders = true },
                        MusicVoyageEntry(
                            MusicTasteText.TITLE,
                            "选择喜欢的歌手与语种，调整每日推荐排序",
                            Icons.Default.Favorite,
                        ) { showTasteSheet = true },
                        MusicVoyageEntry(
                            MusicFeedbackText.TITLE,
                            "查看暂不推荐的歌曲与歌手，可随时撤销",
                            Icons.Default.Favorite,
                        ) {
                            feedbackRecords = MusicFeedbackStore.load(context)
                            showFeedbackSheet = true
                        },
                        MusicVoyageEntry(
                            MusicProfileText.TITLE,
                            "活跃天数、完播率、收听时段与常听歌手",
                            Icons.Default.Favorite,
                        ) { navController.navigateTyped(QfTypedRoute.MusicProfile) },
                        MusicVoyageEntry("收藏歌曲", "${favorites} 首收藏歌曲", Icons.Default.Favorite) { onOpenFavorites() },
                        MusicVoyageEntry("平台账号与歌单", "登录多平台账号并同步歌单", Icons.Default.QueueMusic) {
                            accountTarget = null
                            showPlatformAccounts = true
                        },
                        MusicVoyageEntry(MusicImportText.TITLE, "从分享链接或歌单编号导入其他平台歌单", Icons.Default.QueueMusic) { showImport = true },
                        MusicVoyageEntry("最近播放", "$historyCount 条播放记录", Icons.Default.History) {
                            navController.navigateTyped(QfTypedRoute.MusicHistory) { launchSingleTop = true }
                        },
                        MusicVoyageEntry(
                            "下载管理",
                            if (activeDownloads > 0) "$activeDownloads 个任务进行中" else "查看下载任务与保存结果",
                            Icons.Default.Download,
                        ) { navController.navigateTyped(QfTypedRoute.MusicDownloads) { launchSingleTop = true } },
                    )
                )
            }
            item {
                MusicVoyageEntryGroup(
                    kicker = "PREFERENCES · 设置",
                    title = "偏好与维护",
                    entries = listOf(
                        MusicVoyageEntry("音源生态", "切换音乐源与默认搜索源", Icons.Default.Language) { onOpenEcosystem() },
                        MusicVoyageEntry("音乐主题", "暖纸、原生、iOS、液态玻璃四套视觉风格", Icons.Default.Palette) { showTheme = true },
                        MusicVoyageEntry("播放方式", "与其他应用一起播放、打断与恢复", Icons.Default.Headphones) { showFocusSettings = true },
                        MusicVoyageEntry(MusicBackgroundText.TITLE, "播放通知、电池优化与自启动状态检查", Icons.Default.Notifications) { showBackground = true },
                        MusicVoyageEntry(MusicStatusText.LYRICS, "状态栏歌词、逐字显示与 SuperLyric 服务检测", Icons.Default.Headphones) { showStatusLyrics = true },
                        MusicVoyageEntry("缓存设置", "边听边缓存、缓存上限与清理", Icons.Default.Storage) { showCacheSettings = true },
                        MusicVoyageEntry("音乐诊断", "查看播放状态、队列、缓存与音源健康度", Icons.Default.Info) { showDiagnostics = true },
                        MusicVoyageEntry("运行日志", "查看音乐模块运行日志，帮助定位问题", Icons.Default.Info) { showLog = true },
                        MusicVoyageEntry("清除缓存", "清理封面与临时缓存", Icons.Default.Storage) { showClearCache = true },
                        MusicVoyageEntry("关于音乐", "版本信息与开源说明", Icons.Default.Info) { showAbout = true },
                    )
                )
            }
        }
    }

    if (showEditProfile) {
        AlertDialog(
            onDismissRequest = { showEditProfile = false },
            title = { Text("编辑个人信息") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    MochiTextField(
                        value = editName,
                        onValueChange = { editName = it },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = "昵称",
                        singleLine = true,
                    )
                    MochiTextField(
                        value = editSign,
                        onValueChange = { editSign = it },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = "签名",
                        singleLine = true,
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    if (editName.isNotBlank()) {
                        MusicProfile.setNickname(context, editName)
                        nickname = editName
                    }
                    MusicProfile.setSignature(context, editSign)
                    signature = editSign
                    showEditProfile = false
                }) { Text("保存") }
            },
            dismissButton = { TextButton(onClick = { showEditProfile = false }) { Text("取消") } }
        )
    }

    if (showCacheSettings) {
        MusicCacheSheet(onDismiss = { showCacheSettings = false })
    }

    if (showTasteSheet) {
        MusicTasteSheet(
            taste = tasteSettings,
            candidates = tasteCandidates,
            onboarding = false,
            onSave = { next ->
                val saved = next.sanitized()
                if (!MusicTasteStore.save(context, saved)) {
                    false
                } else {
                    tasteSettings = saved
                    val merged = MusicTasteRules.mergeIntoDaily(MusicDailyStore.load(context), saved)
                    MusicDailyStore.save(context, merged)
                }
            },
            onOpenTasteData = {
                showTasteSheet = false
                navController.navigateTyped(QfTypedRoute.MusicProfile) { launchSingleTop = true }
            },
            onDismiss = { showTasteSheet = false },
        )
    }

    if (showFeedbackSheet) {
        MusicFeedbackSheet(
            records = feedbackRecords,
            onUndo = { record ->
                val ok = MusicFeedbackController.undo(context, record)
                if (ok) {
                    feedbackRecords = MusicFeedbackStore.load(context)
                    tasteSettings = MusicTasteStore.load(context)
                }
                ok
            },
            onDismiss = { showFeedbackSheet = false },
        )
    }

    if (showFocusSettings) {
        MusicFocusSheet(onDismiss = { showFocusSettings = false })
    }

    if (showClearCache) {
        // 快照含 cacheDir 递归统计（IO），异步取，避免弹窗打开瞬间卡死主线程
        val cacheSnapshot by produceState<MusicDiagnostics.Snapshot?>(null) {
            value = MusicDiagnostics.snapshot(context, container.media)
        }
        AlertDialog(
            onDismissRequest = { showClearCache = false },
            title = { Text("缓存管理") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    // 局部变量：produceState 委托属性 getter 自定义，不能 smart cast
                    val snap = cacheSnapshot
                    if (snap == null) {
                        Text("正在统计缓存…", style = MaterialTheme.typography.bodySmall)
                    } else {
                        Text("播放地址缓存：${snap.urlCacheEntries} 条", style = MaterialTheme.typography.bodySmall)
                        Text("歌词缓存：${snap.lyricCacheEntries} 条", style = MaterialTheme.typography.bodySmall)
                        Text("临时缓存：${snap.tempCacheMb} MB", style = MaterialTheme.typography.bodySmall)
                    }
                    Text("清理后不会删除收藏、歌单和播放历史。", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            },
            confirmButton = {
                TextButton(onClick = { clearCache() }) { Text("清理缓存", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { showClearCache = false }) { Text("取消") } }
        )
    }

    if (showTheme) {
        MusicThemeSheet(onDismiss = { showTheme = false })
    }

    if (showAbout) {
        AlertDialog(
            onDismissRequest = { showAbout = false },
            title = { Text("关于音乐") },
            text = {
                Text(
                    "清风工具箱 · 音乐模块\n支持自定义音源脚本与多音源搜索。\n\n歌词解析与对齐部分改编自 MeloX（https://github.com/youshen2/MeloX），适用 GNU GPL v3。该部分按 GPL-3.0 提供，不附带任何担保。\n\n查看完整许可证及源码中的第三方声明：",
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                Row {
                    TextButton(onClick = { showMeloXLicense = true }) { Text("查看 GPL-3.0") }
                    TextButton(onClick = { showAbout = false }) { Text("知道了") }
                }
            }
        )
    }
    if (showMeloXLicense) {
        AlertDialog(
            onDismissRequest = { showMeloXLicense = false },
            title = { Text("MeloX · GNU GPL v3") },
            text = {
                Column(
                    Modifier.fillMaxWidth().heightIn(max = 440.dp).verticalScroll(rememberScrollState())
                ) {
                    Text(meloXLicenseText, style = MaterialTheme.typography.bodySmall)
                }
            },
            confirmButton = { TextButton(onClick = { showMeloXLicense = false }) { Text("关闭") } }
        )
    }
    if (showLog) {
        MusicLogDialog(onDismiss = { showLog = false })
    }
    if (showDiagnostics) {
        MusicDiagnosticsDialog(container = container, onDismiss = { showDiagnostics = false })
    }
    if (showReminders) {
        MusicRemindersSheet(
            onDismiss = {
                showReminders = false
                reminderCount = MusicReminderStore.active(context).size
            },
            onOpenPlaylist = { id ->
                showReminders = false
                reminderCount = MusicReminderStore.active(context).size
                navController.navigateTyped(QfTypedRoute.PlaylistDetail(id)) { launchSingleTop = true }
            },
        )
    }
    if (showBackground) {
        MusicBackgroundSheet(onDismiss = { showBackground = false })
    }
    if (showStatusLyrics) {
        MusicStatusSheet(onDismiss = { showStatusLyrics = false })
    }
    if (showImport) {
        MusicImportSheet(
            navController = navController,
            container = container,
            onDismiss = { showImport = false },
        )
    }
    if (showPlatformAccounts) {
        MusicAccountCenterSheet(
            navController = navController,
            container = container,
            initialPlatform = accountTarget,
            onDismiss = {
                showPlatformAccounts = false
                accountTarget = null
                accountRefreshTick++
            },
        )
    }
}

/** 我的页平台账号区：替代原“音乐爱好者”静态账号字样，展示各平台真实登录状态与昵称，点卡片直接登录/管理。 */
@Composable
private fun MusicMinePlatformAccountsCard(
    loggedInPlatforms: List<MusicAccountPlatform>,
    profiles: Map<MusicAccountPlatform, MusicAccountProfile>,
    onOpenAll: () -> Unit,
    onPlatformClick: (MusicAccountPlatform) -> Unit,
) {
    val loggedSet = remember(loggedInPlatforms) { loggedInPlatforms.toSet() }
    val shape = RoundedCornerShape(26.dp)
    Surface(
        shape = shape,
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.86f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 13.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("平台账号", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        if (loggedInPlatforms.isEmpty()) "还没有登录平台账号，点下方平台即可登录并显示账号信息"
                        else "已连接 ${loggedInPlatforms.size}/${MusicAccountPlatform.entries.size} 个平台 · 点卡片登录或管理账号",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                TextButton(onClick = onOpenAll) { Text("管理全部") }
            }
            MusicAccountPlatform.entries.chunked(2).forEach { rowPlatforms ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    rowPlatforms.forEach { platform ->
                        val loggedIn = platform in loggedSet
                        val profile = profiles[platform]
                        Surface(
                            onClick = { onPlatformClick(platform) },
                            shape = RoundedCornerShape(18.dp),
                            color = if (loggedIn) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.42f)
                            else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.36f),
                            border = BorderStroke(
                                1.dp,
                                if (loggedIn) MaterialTheme.colorScheme.primary.copy(alpha = 0.32f)
                                else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
                            ),
                            modifier = Modifier.weight(1f),
                        ) {
                            Row(
                                Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                MusicAccountBrandAvatar(
                                    platform = platform,
                                    profile = profile,
                                    loggedIn = loggedIn,
                                    size = 34.dp,
                                )
                                Spacer(Modifier.width(8.dp))
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                                    Text(
                                        platform.title,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        if (loggedIn) {
                                            profile?.nickname?.takeIf { it.isNotBlank() } ?: "已登录 · 点击查看"
                                        } else {
                                            "未登录 · 点击登录"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (loggedIn) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    if (loggedIn && profile?.vip == true) {
                                        Text(
                                            profile.vipLabel.ifBlank { "会员账号" },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                            }
                        }
                    }
                    if (rowPlatforms.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}
@Composable
private fun MusicSourceHealthCard(stats: List<MusicSourceHealthManager.Stats>) {
    val dark = LocalThemeDark.current
    if (MusicThemeState.isVoyage()) {
        Column(Modifier.fillMaxWidth()) {
            MusicVoyageSectionHeader(
                kicker = "SOURCE HEALTH",
                title = "音源健康",
                subtitle = "根据实际播放结果记录表现，用于后续取链优化",
            )
            val shape = RoundedCornerShape(22.dp)
            Column(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .clip(shape)
                    .background(MusicVoyage.card(dark).copy(alpha = if (dark) 0.88f else 0.76f))
                    .border(1.dp, MusicVoyage.line(dark), shape)
                    .padding(horizontal = 14.dp, vertical = 12.dp)
            ) {
                if (stats.isEmpty()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        MusicVoyageHaloIcon(Icons.Default.Language, MusicVoyage.accent(dark), size = 32.dp, iconSize = 16.dp)
                        Spacer(Modifier.width(9.dp))
                        Text("尚未积累性能数据，播放后会自动统计。", style = MaterialTheme.typography.bodySmall, color = MusicVoyage.muted(dark))
                    }
                } else {
                    stats.forEachIndexed { index, item ->
                        Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                (index + 1).toString().padStart(2, '0'),
                                color = MusicVoyage.accent(dark),
                                fontFamily = MusicVoyage.DisplayFamily,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.width(24.dp),
                            )
                            Text(item.source, color = MusicVoyage.ink(dark), fontSize = 12.sp, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            val total = (item.success + item.failure).coerceAtLeast(1)
                            val rate = (item.success * 100 / total).coerceIn(0, 100)
                            Text(
                                buildString {
                                    append("$rate%")
                                    if (item.avgLatencyMs > 0) append(" · ${item.avgLatencyMs}ms")
                                    if (item.consecutiveFailures > 0) append(" · 连败 ${item.consecutiveFailures}")
                                },
                                fontSize = 9.5.sp,
                                color = if (item.consecutiveFailures >= 2) MaterialTheme.colorScheme.error else MusicVoyage.muted(dark),
                            )
                        }
                    }
                }
            }
        }
        return
    }
    // 固定卡片大小（不铺满整行）：外层 Box 居中，宽 300dp，背景透明
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = musicCardColor(dark),
        modifier = Modifier.fillMaxWidth(0.92f).widthIn(max = 520.dp).padding(vertical = 4.dp),
    ) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 13.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Language, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Column(Modifier.weight(1f)) {
                    Text("音源健康", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    Text("根据实际播放结果记录音源表现，用于后续取链优化", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Spacer(Modifier.height(8.dp))
            if (stats.isEmpty()) {
                Text("尚未积累性能数据，播放后会自动统计。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                stats.forEachIndexed { index, item ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("${index + 1}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, modifier = Modifier.width(18.dp))
                        Text(item.source, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        val total = (item.success + item.failure).coerceAtLeast(1)
                        val rate = (item.success * 100 / total).coerceIn(0, 100)
                        Text(
                            buildString {
                                append("$rate%")
                                if (item.avgLatencyMs > 0) append(" · ${item.avgLatencyMs}ms")
                                if (item.consecutiveFailures > 0) append(" · 连败 ${item.consecutiveFailures}")
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (item.consecutiveFailures >= 2) MaterialTheme.colorScheme.error
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
    }
}

@Composable
private fun MusicLogDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    LaunchedEffect(Unit) { MusicLog.init(context) }
    val logs = remember { mutableStateOf(MusicLog.merged()) }
    var query by remember { mutableStateOf("") }
    var levelFilter by remember { mutableStateOf("ALL") }
    var showClearConfirm by remember { mutableStateOf(false) }
    val displayed = logs.value.filter { entry ->
        val levelMatches = when (levelFilter) {
            "ERROR" -> entry.level == "E"
            "WARN" -> entry.level == "W"
            "TRACE" -> entry.msg.contains("trace=", ignoreCase = true) || entry.tag.equals("trace", true)
            else -> true
        }
        val queryMatches = query.isBlank() ||
            entry.msg.contains(query, ignoreCase = true) ||
            entry.tag.contains(query, ignoreCase = true) ||
            entry.level.contains(query, ignoreCase = true)
        levelMatches && queryMatches
    }
    val errCount = logs.value.count { it.level == "E" }
    val warnCount = logs.value.count { it.level == "W" }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("音乐运行日志", modifier = Modifier.weight(1f))
                if (errCount > 0) {
                    Surface(shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.error.copy(alpha = 0.12f)) {
                        Text("$errCount 错误", style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp))
                    }
                }
            }
        },
        text = {
            Column {
                val sizeBytes = MusicLog.fileSizeBytes()
                val sizeStr = when {
                    sizeBytes >= 1024 * 1024 -> "%.1f MB".format(Locale.getDefault(), sizeBytes / 1024f / 1024f)
                    sizeBytes >= 1024 -> "%.1f KB".format(Locale.getDefault(), sizeBytes / 1024f)
                    else -> "$sizeBytes B"
                }
                Text("内部日志 · $sizeStr · ${logs.value.size} 条 · 错误 $errCount · 警告 $warnCount",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(6.dp))
                MochiTextField(
                    value = query,
                    onValueChange = { query = it },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = "搜索 Trace ID / 歌曲 / 音源 / 阶段",
                    singleLine = true,
                )
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    listOf("ALL" to "全部", "ERROR" to "错误", "WARN" to "警告", "TRACE" to "Trace").forEach { (key, label) ->
                        TextButton(onClick = { levelFilter = key }) {
                            Text(if (levelFilter == key) "• $label" else label,
                                color = if (levelFilter == key) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = { logs.value = MusicLog.merged() }) { Text("刷新") }
                    TextButton(onClick = {
                        val exportText = displayed.take(600).joinToString("\n") {
                            "${it.time} ${it.level} [${it.tag}] ${it.msg}"
                        }
                        clipboard.setText(AnnotatedString(exportText))
                    }, enabled = displayed.isNotEmpty()) { Text("复制筛选结果") }
                    TextButton(onClick = { showClearConfirm = true }) { Text("清空") }
                }
                if (displayed.isEmpty()) {
                    Text(
                        if (logs.value.isEmpty()) "暂无日志。请先搜索或播放一首歌曲，再回来查看。" else "没有符合当前筛选条件的日志。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                LazyColumn(Modifier.heightIn(max = 340.dp)) {
                    items(displayed, key = { it.time + "_" + it.tag + "_" + it.msg.hashCode() }) { entry ->
                        Column(Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(entry.time, style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Spacer(Modifier.width(6.dp))
                                Text(entry.level, style = MaterialTheme.typography.labelSmall,
                                    color = when (entry.level) {
                                        "E" -> MaterialTheme.colorScheme.error
                                        "W" -> MaterialTheme.colorScheme.tertiary
                                        else -> MaterialTheme.colorScheme.primary
                                    }, fontWeight = FontWeight.Bold)
                                Spacer(Modifier.width(6.dp))
                                Text("[${entry.tag}]", style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Text(entry.msg, style = MaterialTheme.typography.bodySmall,
                                color = if (entry.level == "E") MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                                maxLines = if (entry.level == "E" || entry.msg.contains("trace=")) 5 else 3,
                                overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("关闭") } },
    )

    if (showClearConfirm) {
        AlertDialog(
            onDismissRequest = { showClearConfirm = false },
            title = { Text("清空运行日志") },
            text = { Text("将删除内部存储中的日志文件与内存日志，无法恢复。确定继续？") },
            confirmButton = {
                TextButton(onClick = {
                    MusicLog.clear()
                    logs.value = emptyList()
                    showClearConfirm = false
                }) { Text("清空", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { showClearConfirm = false }) { Text("取消") } }
        )
    }
}

@Composable
private fun MusicDiagnosticsDialog(
    container: AppContainer,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val snapshot by produceState<MusicDiagnostics.Snapshot?>(null) {
        value = MusicDiagnostics.snapshot(context, container.media)
    }
    var compatibilityRequest by remember { mutableStateOf(0) }
    val compatibility by produceState<List<LxRuntime.SourceCompatibility>?>(null, compatibilityRequest) {
        if (compatibilityRequest > 0) value = LxRuntime.inspectCompatibility(context)
    }
    var apiRequest by remember { mutableStateOf(0) }
    val apiProbes by produceState<List<MusicApiDiagnostics.Probe>?>(null, apiRequest) {
        if (apiRequest > 0) {
            value = null
            value = MusicApiDiagnostics.run(context, container.media)
        }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("音乐诊断中心") },
        text = {
            Column(
                Modifier.fillMaxWidth().heightIn(max = 520.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(7.dp),
            ) {
                val snap = snapshot
                if (snap == null) {
                    Text("正在收集诊断信息…", style = MaterialTheme.typography.bodySmall)
                } else {
                    Text("播放状态：${snap.phase}", style = MaterialTheme.typography.bodySmall)
                    Text(if (snap.title.isBlank()) "当前没有播放歌曲" else "当前：${snap.title}",
                        style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text("队列：${snap.queueIndex + 1}/${snap.queueSize.coerceAtLeast(0)}", style = MaterialTheme.typography.bodySmall)
                    Text("音源：${snap.source.ifBlank { "未记录" }} · 音质：${snap.quality.ifBlank { "自动" }}",
                        style = MaterialTheme.typography.bodySmall)
                    Text("网络：${snap.networkType} · ${if (snap.validatedInternet) "已验证可联网" else "未验证/离线"}",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (snap.validatedInternet) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error)
                    Text("播放地址缓存：${snap.urlCacheEntries} 条 · 歌词缓存：${snap.lyricCacheEntries} 条 · 临时缓存：${snap.tempCacheMb} MB",
                        style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(2.dp))
                    Text("音源健康", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                    if (snap.sourceHealth.isEmpty()) {
                        Text("暂无样本，实际播放后会自动累计。", style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else {
                        snap.sourceHealth.forEachIndexed { index, item ->
                            val total = (item.success + item.failure).coerceAtLeast(1)
                            val rate = (item.success * 100 / total).coerceIn(0, 100)
                            Text(
                                buildString {
                                    append("${index + 1}. ${item.source} · 成功率 $rate% · 均延迟 ${item.avgLatencyMs}ms · 连败 ${item.consecutiveFailures}")
                                    if (item.lastFailureReason.isNotBlank()) append(" · 最近失败 ${item.lastFailureReason}")
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = if (item.consecutiveFailures >= 2) MaterialTheme.colorScheme.error
                                    else MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
                Spacer(Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("接口与音源体检", modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                    TextButton(onClick = { apiRequest += 1 }) { Text(if (apiProbes == null) "开始检测" else "重新检测") }
                }
                Text("会主动请求一次轻量搜索并探测当前播放地址；只显示主机、状态码、延迟和结果数，不显示签名 URL。",
                    style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                when {
                    apiRequest == 0 && apiProbes == null -> Text("点击“开始检测”检查代理、网易云直连、QQ、酷狗、酷我、当前播放地址和脚本音源状态。",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    apiProbes == null -> Text("正在体检接口…", style = MaterialTheme.typography.bodySmall)
                    apiProbes!!.isEmpty() -> Text("没有返回诊断结果。", style = MaterialTheme.typography.bodySmall)
                    else -> apiProbes!!.forEach { probe ->
                        val color = when (probe.status) {
                            MusicApiDiagnostics.Status.OK -> MaterialTheme.colorScheme.primary
                            MusicApiDiagnostics.Status.FAIL -> MaterialTheme.colorScheme.error
                            MusicApiDiagnostics.Status.SKIP -> MaterialTheme.colorScheme.onSurfaceVariant
                        }
                        Text(
                            buildString {
                                append(if (probe.status == MusicApiDiagnostics.Status.FAIL) "✕ " else if (probe.status == MusicApiDiagnostics.Status.SKIP) "— " else "✓ ")
                                append("[${probe.group}] ${probe.name}")
                                if (probe.latencyMs > 0) append(" · ${probe.latencyMs}ms")
                                append(" · ${probe.detail}")
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = color,
                        )
                    }
                }
                Spacer(Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("脚本音源兼容矩阵", modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                    TextButton(onClick = { compatibilityRequest += 1 }) { Text("检查脚本") }
                }
                Text("仅加载脚本并读取握手声明；诊断本身不调用搜索或 musicUrl，脚本自带的初始化代码仍按其实现执行。",
                    style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                when {
                    compatibilityRequest == 0 -> Text("点击“检查脚本”查看启用源的播放、歌词、封面和音质能力。",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    compatibility == null -> Text("正在检查脚本引擎…", style = MaterialTheme.typography.bodySmall)
                    compatibility!!.isEmpty() -> Text("没有启用的脚本音源。", style = MaterialTheme.typography.bodySmall)
                    else -> compatibility!!.forEach { item ->
                        Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)) {
                            Column(Modifier.fillMaxWidth().padding(10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(item.name, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(item.status, style = MaterialTheme.typography.labelSmall,
                                        color = if (item.supportsMusicUrl) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error)
                                }
                                Text("${item.version} · ${item.elapsedMs}ms · ${item.detail}",
                                    style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text("平台：${item.platformIds.joinToString().ifBlank { "未识别" }}",
                                    style = MaterialTheme.typography.labelSmall)
                                Text("能力：播放 ${if (item.supportsMusicUrl) "✓" else "—"} · 歌词 ${if (item.supportsLyrics) "✓" else "—"} · 封面 ${if (item.supportsCover) "✓" else "—"}",
                                    style = MaterialTheme.typography.labelSmall)
                                Text("音质：${item.qualities.joinToString().ifBlank { "脚本未声明" }}",
                                    style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("关闭") } },
    )
}

@Composable
private fun MineEntry(title: String, subtitle: String, icon: ImageVector, onClick: () -> Unit) {
    // 固定卡片大小（不铺满整行）：宽 300dp 居中，背景透明
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        // 卡片背景透明（透出氛围光），不叠白色块
        color = musicCardColor(LocalThemeDark.current),
        modifier = Modifier.fillMaxWidth(0.92f).widthIn(max = 520.dp).padding(vertical = 3.dp)
    ) {
        Row(Modifier.padding(horizontal = 16.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(title, fontWeight = FontWeight.Medium)
                Text(subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f))
        }
    }
    }
}