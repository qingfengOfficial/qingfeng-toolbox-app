from pathlib import Path
import hashlib
import re

ROOT = Path(__file__).resolve().parents[1]
base = ROOT / "app/src/main/java/com/toolbox/allinone"
watch_kt = (base / "media/onlinecinema/CinemaWatchStore.kt").read_text(encoding="utf-8")
player_kt = (base / "media/onlinecinema/OnlineCinemaPlayerScreen.kt").read_text(encoding="utf-8")
screen_kt = (base / "media/onlinecinema/OnlineCinemaScreen.kt").read_text(encoding="utf-8")
hall_kt = (base / "media/onlinecinema/CinemaHallUi.kt").read_text(encoding="utf-8")
main_kt = (base / "ui/MainScreen.kt").read_text(encoding="utf-8")
version_kt = (base / "core/AppVersion.kt").read_text(encoding="utf-8")
preview_kt = (ROOT / "app/src/screenshotTest/kotlin/com/toolbox/allinone/ui/preview/CinemaShowcaseScreenshotTest.kt").read_text(encoding="utf-8")
changelog = (ROOT / "CHANGELOG_v2.6.md").read_text(encoding="utf-8")

checks = []
def check(name, ok):
    checks.append((name, bool(ok)))

# 1. 进度模型、快照与直播历史
check("进度模型新增 watchedEpisodeNumbers 且 95% 完结与徽标口径不变", "val watchedEpisodeNumbers: List<Int> = emptyList()," in watch_kt and "durationMs > 0L && positionMs >= durationMs * 95L / 100L" in watch_kt and 'episodeCount > 1 -> if (isCompleted && episodeIndex >= episodeCount - 1) "已看完" else "看到 ${displayEpisodeLabel}"' in watch_kt)
check("新增 CinemaLiveHistory 直播观看记录模型", all(x in watch_kt for x in ["data class CinemaLiveHistory(", "val channelId: String,", "val backupUrls: List<String> = emptyList(),", "val group: String = \"\",", "val watchedAt: Long = 0L,"]))
check("continueWatchingAll 跨频道排序/去重/快照回退/最多 6 部", all(x in watch_kt for x in [
    "fun continueWatchingAll(", ".filter { it.sourceKind != \"live\" && it.filmIdentifier.isNotBlank() }",
    ".sortedByDescending { it.updatedAt }", "preferred[watch.filmIdentifier]", "?: snapshots[watch.filmIdentifier]",
    "?: watchToFilmSnapshot(watch)", ".take(6)"]))
check("watchToFilmSnapshot 兼容公版与旧版单集接口记录", all(x in watch_kt for x in [
    "fun watchToFilmSnapshot(watch: CinemaWatchProgress): CinemaFilm?", "if (watch.sourceKind == \"live\") return null",
    "sourceKind = watch.sourceKind.trim().ifBlank { \"archive\" }", "playUrls = listOfNotNull(playUrl),",
    "val fallbackEpisode = CinemaCmsEpisode(", "episodes = listOf(fallbackEpisode),"]))
check("存储常量包含 120 进度 / 40 快照 / 70 万字符预算 / 12 直播", all(x in watch_kt for x in [
    "const val MAX_PROGRESS = 120", "const val MAX_WATCHED_EPISODES = 500", "const val MAX_SNAPSHOTS = 40",
    "const val MAX_SNAPSHOT_EPISODES = 500", "const val MAX_SNAPSHOT_CHARS = 700_000", "const val MAX_LIVE = 12",
    'const val KEY_SNAPSHOTS = "film_snapshots"', 'const val KEY_LIVE = "live_history"']))
check("save 合并已看集数并把完结集加入 watchedEpisodeNumbers", all(x in watch_kt for x in [
    "val mergedWatched = (", "existing?.watchedEpisodeNumbers.orEmpty() +", "clean.watchedEpisodeNumbers +",
    "if (clean.isCompleted) listOf(clean.episodeNumber) else emptyList()", ".distinct()", ".sorted()", ".takeLast(MAX_WATCHED_EPISODES)"]))
check("remove 同步删进度与快照，clearWatchHistory 清两键且不动直播历史", "persistProgress(all().filterNot { it.filmIdentifier == key })" in watch_kt and "persistSnapshots(readSnapshots().filterNot { it.identifier == key })" in watch_kt and "fun clearWatchHistory()" in watch_kt and "prefs.edit().remove(KEY_PROGRESS).remove(KEY_SNAPSHOTS).apply()" in watch_kt)
check("rememberFilm / snapshots 使用 6×500 与预算裁剪序列化快照", all(x in watch_kt for x in [
    "fun rememberFilm(film: CinemaFilm)", "fun snapshots(): Map<String, CinemaFilm>", "val lines = film.cmsLines.take(6).mapIndexedNotNull",
    "}.take(MAX_SNAPSHOT_EPISODES)", "if (array.length() > 0 && size > budget) return@forEach", "private fun filmSnapshotJson(film: CinemaFilm): JSONObject?"]))
check("直播历史读写/记录/移除/清空并校验 URL", all(x in watch_kt for x in [
    "fun liveHistory(): List<CinemaLiveHistory>", "fun recordLive(channel: IptvChannel)", "fun removeLive(channelId: String)",
    "fun clearLiveHistory()", "watchedAt = System.currentTimeMillis(),", "persistLive(listOf(clean) + liveHistory().filterNot { it.channelId == clean.channelId })"]))

# 2. 导航与播放器
check("MainScreen 播放器路由增加 film/kind/resume 参数", all(x in main_kt for x in [
    "&film={film}&kind={kind}&resume={resume}", 'navArgument("film") { defaultValue = "" }',
    'navArgument("kind") { defaultValue = "" }', 'navArgument("resume") { defaultValue = "0" }',
    'encodedFilm = entry.arguments?.getString("film").orEmpty(),', 'watchKind = entry.arguments?.getString("kind").orEmpty(),',
    'resumeMs = entry.arguments?.getString("resume")?.toLongOrNull() ?: 0L,']))
check("播放器签名接收 encodedFilm/watchKind/resumeMs 并解码公版标识", all(x in player_kt for x in [
    "encodedFilm: String = \"\",", "watchKind: String = \"\",", "resumeMs: Long = 0L,",
    "val decodedFilm = remember(encodedFilm)", "val publicUrl = remember(initialUrls) { initialUrls.firstOrNull().orEmpty() }",
    "val initialResume = maxOf(initialSession?.resumePositionMs ?: 0L, resumeMs)"]))
check("公版/无会话 saveWatchProgress 写入 archive 进度与公版片源", all(x in player_kt for x in [
    "if (current == null) {", "// 公版影片没有剧集会话", "val identifier = decodedFilm.trim()",
    "val kind = watchKind.trim().take(16).ifBlank { \"archive\" }", 'filmId = if (kind == "archive") "archive:$identifier" else identifier,',
    'lineName = if (kind == "archive") "公版片源" else "线路 1",', "episodeCount = 1,", "episodeUrl = publicUrl,"]))
check("公版片尾直接记录完结，15 秒循环无条件调用 saveWatchProgress", "saveWatchProgress(null, positionMs, durationMs)" in player_kt and "saveWatchProgress(currentSession, position, duration)" in player_kt)
check("选集抽屉打开/换线后按集 URL 刷新记录并传已看集与当前进度", all(x in player_kt for x in [
    "LaunchedEffect(episodeDrawerOpen, activeSession?.filmIdentifier, activeSession?.activeEpisode?.url)",
    "watchStore.find(identifier)", "watchedEpisodeNumbers = activeWatchRecord?.watchedEpisodeNumbers.orEmpty().toSet(),",
    "it.episodeUrl == session.activeEpisode?.url && !it.isCompleted",
    "watchedEpisodeNumbers: Set<Int> = emptySet(),", "currentEpisodeProgressPercent: Int? = null,"]))
check("选集格子显示已看/正在追与进度条，并去掉 Material3 默认停止点", all(x in player_kt for x in [
    "val watched = !active && episode.index in watchedEpisodeNumbers", 'activeProgress?.let { "正在追 · $it%" } ?: "正在追"',
    'Icons.Default.Check', "watched -> Color(0xFF16263E)", "gapSize = (-1).dp", "drawStopIndicator = {}"]))

# 3. 影视 UI 组件
check("CinemaWatchManagerContent 管理面板：标题/条数/入口/清空/完成/删除", all(x in hall_kt for x in [
    "internal fun CinemaWatchManagerContent(", "records: List<CinemaWatchProgress>,", "onOpen: (CinemaWatchProgress) -> Unit,",
    "onRemove: (CinemaWatchProgress) -> Unit,", "onClear: () -> Unit,", "onDismiss: () -> Unit,",
    'Text("观看记录"', '"${records.size} 部 · 按最近观看排序 · 仅保存在本机"', 'Text("清空全部"',
    '"完成",', "Icons.Default.DeleteOutline", "Icons.Default.History", 'Text("还没有观看记录"']))
check("管理面板按接口/公版切换图标与标签并显示进度条", all(x in hall_kt for x in [
    "if (isCms) Icons.Default.SettingsEthernet else Icons.Default.Movie",
    'CinemaWatchKindPill(if (isCms) "接口剧集" else "公版影片", accent)', 'record.episodeCount > 1 -> "看到 ${record.displayEpisodeLabel} · ${record.progressPercent}%"',
    "progress = { record.progressFraction }", "heightIn(max = 430.dp)"]))
check("CinemaLiveHistoryCard 直播最近观看卡片含相对时间与移除，112dp 防裁切", all(x in hall_kt for x in [
    "internal fun CinemaLiveHistoryCard(", "history: CinemaLiveHistory,", "nowMs: Long,", "onOpen: () -> Unit,", "onRemove: () -> Unit,",
    ".height(112.dp)", "cinemaWatchRelativeTime(history.watchedAt, nowMs)", 'Text("继续观看"', 'contentDescription = "移除 ${history.name} 直播记录"',
    'diff < 60_000L -> "刚刚"', 'diff < 3_600_000L -> "${(diff / 60_000L).coerceAtLeast(1)} 分钟前"']))
check("公版详情 selectedWatch 按 sourceKind 匹配并显示继续播放百分比", all(x in hall_kt for x in [
    "if (film.isCmsSource) {", "saved.sourceKind == film.sourceKind && !saved.isCompleted && saved.positionMs > 0L",
    '"继续播放$episodePart$percentPart"', "selectedWatch.progressPercent"]))
check("观看进度条统一关闭默认 stop indicator 与 gap", hall_kt.count("drawStopIndicator = {}") >= 2 and hall_kt.count("gapSize = (-1).dp") >= 2 and "import androidx.compose.foundation.clickable" in hall_kt and "import androidx.compose.foundation.layout.heightIn" in hall_kt)

# 4. 主屏接线
check("主屏维护进度/快照/直播历史状态与统一刷新函数", all(x in screen_kt for x in [
    "var watchRecords by remember { mutableStateOf(watchStore.all()) }", "var filmSnapshots by remember { mutableStateOf(watchStore.snapshots()) }",
    "var liveHistory by remember { mutableStateOf(watchStore.liveHistory()) }", "fun refreshWatchState()", "filmSnapshots = watchStore.snapshots()",
    "watchByFilm = records.associateBy { it.filmIdentifier }", "refreshWatchState()"]))
check("片库继续观看改用 continueWatchingAll 并带管理入口", "continueWatchingAll(watchByFilm, filmSnapshots, films)" in screen_kt and 'actionLabel = "管理"' in screen_kt and "onAction = { showWatchManager = true }" in screen_kt)
check("openPlayer 把 film/kind/resume 编进路由", all(x in screen_kt for x in [
    "watchFilm: String = \"\",", "watchKind: String = \"\",", "initialResumeMs: Long = 0L,",
    '"&film=$filmToken&kind=${Uri.encode(watchKind.take(16))}"', "if (initialResumeMs > 0L) \"&resume=$initialResumeMs\" else \"\""]))
check("公版 resumeTargetFor 返回未看完位置，CMS 仍按集 URL 续播", 'if (!film.isCmsSource) {' in screen_kt and "it.sourceKind == film.sourceKind && !it.isCompleted && it.positionMs > 0L" in screen_kt and "return null to resumeMs" in screen_kt)
check("CMS 播放前同步 rememberFilm（避免导航取消协程），公版解析后存快照并传路由参数", "runCatching { watchStore.rememberFilm(film) }" in screen_kt and "withContext(Dispatchers.IO) { runCatching { watchStore.rememberFilm(playback.film) } }" in screen_kt and "watchFilm = playback.film.identifier," in screen_kt and "watchKind = playback.film.sourceKind," in screen_kt and "initialResumeMs = initialPositionMs," in screen_kt)
check("openChannel 记录直播历史并刷新列表", "runCatching { watchStore.recordLive(channel) }" in screen_kt and "liveHistory = watchStore.liveHistory()" in screen_kt)
check("直播页新增最近观看分区与卡片、单条移除与清空确认", all(x in screen_kt for x in [
    'title = "最近观看"', 'subtitle = "${liveHistory.size} 个直播频道 · 点按继续观看"', 'actionLabel = "清空"',
    "CinemaLiveHistoryCard(", "watchStore.removeLive(history.channelId)", 'title = { Text("清空直播观看记录？") }', "watchStore.clearLiveHistory()"]))
check("观看记录 ModalBottomSheet 与清空确认对话框接入", all(x in screen_kt for x in [
    "if (showWatchManager) {", "ModalBottomSheet(", "CinemaWatchManagerContent(",
    'records = watchRecords.filter { it.sourceKind != "live" }', "filmSnapshots[record.filmIdentifier] ?: watchToFilmSnapshot(record)",
    "watchStore.remove(record.filmIdentifier)", "watchStore.clearWatchHistory()", 'title = { Text("清空全部观看记录？") }']))

# 5. 预览 / 参考图 / 图册
previews = re.findall(r'@Preview\(name = "([^"]+)"', preview_kt)
check("清风影厅预览扩为 12 张且全部带 @PreviewTest", len(previews) == 12 and preview_kt.count("@PreviewTest") == 12 and "清风影厅观看记录" in previews)
check("新增观看记录预览 390×600 与直播 1184dp 等高度定稿", all(x in preview_kt for x in [
    'name = "清风影厅观看记录", widthDp = 390, heightDp = 600',
    'name = "清风影厅直播", widthDp = 390, heightDp = 1184',
    'name = "清风影厅片库", widthDp = 390, heightDp = 1340',
    'name = "清风影厅收藏", widthDp = 390, heightDp = 792',
    'name = "清风影厅暗色片库", widthDp = 390, heightDp = 1020',
    'name = "清风影厅接口", widthDp = 390, heightDp = 1296',
    'name = "清风影厅接口详情", widthDp = 390, heightDp = 1232',
    'name = "清风影厅播放器选集", widthDp = 390, heightDp = 620']))
check("样例新增公版 38% 记录与已看集，详情/抽屉/直播卡片都接入", all(x in preview_kt for x in [
    "sourceKind = \"archive\",", "positionMs = 2_280_000L,", "watchedEpisodeNumbers = listOf(1, 2),",
    "watch = sampleWatchByFilm[sampleFilms.first().identifier],", "watchedEpisodeNumbers = setOf(1, 2),", "currentEpisodeProgressPercent = 35,",
    "CinemaLiveHistoryCard(", "CinemaWatchManagerContent(", '"大都会"']))
ref_dir = ROOT / "app/src/screenshotTestDebug/reference/com/toolbox/allinone/ui/preview/CinemaShowcaseScreenshotTestKt"
ref_files = sorted(ref_dir.glob("*.png"))
album = ROOT.parent / "界面设计图-v2.6"
idx_text = (album / "索引.txt").read_text(encoding="utf-8")
stale = [
    ref_dir / "CinemaLiveShowcaseScreenshot_清风影厅直播_a596d377_0.png",
    ref_dir / "CinemaLiveShowcaseScreenshot_清风影厅直播_62073e3f_0.png",
    ref_dir / "CinemaLibraryShowcaseScreenshot_清风影厅片库_c38f6f9f_0.png",
    ref_dir / "CinemaFavoritesShowcaseScreenshot_清风影厅收藏_3c3dfcb5_0.png",
    ref_dir / "CinemaLibraryDarkShowcaseScreenshot_清风影厅暗色片库_c5b43e77_0.png",
    ref_dir / "CinemaApiShowcaseScreenshot_清风影厅接口_e883c988_0.png",
]
check("参考目录只保留 12 张最新图且无旧高度/旧直播 hash 残留", len(ref_files) == 12 and all(not p.exists() for p in stale))
check("图册索引扩为 104 行且 90–101 齐全", len(idx_text.splitlines()) == 104 and all(f"{n}-清风影厅-" in idx_text for n in range(90, 102)))
mapping = [
    ("CinemaLibraryShowcaseScreenshot_*.png", "90-清风影厅-片库.png"),
    ("CinemaLiveShowcaseScreenshot_*.png", "91-清风影厅-直播.png"),
    ("CinemaFavoritesShowcaseScreenshot_*.png", "92-清风影厅-收藏.png"),
    ("CinemaFilmDetailShowcaseScreenshot_*.png", "93-清风影厅-影片详情.png"),
    ("CinemaLibraryDarkShowcaseScreenshot_*.png", "94-清风影厅-暗色片库.png"),
    ("CinemaLoadingShowcaseScreenshot_*.png", "95-清风影厅-片库加载.png"),
    ("CinemaApiShowcaseScreenshot_*.png", "96-清风影厅-接口.png"),
    ("CinemaApiDetailShowcaseScreenshot_*.png", "97-清风影厅-接口详情.png"),
    ("CinemaPlayerEpisodesShowcaseScreenshot_*.png", "98-清风影厅-播放器选集.png"),
    ("CinemaEndNextShowcaseScreenshot_*.png", "99-清风影厅-片尾提示.png"),
    ("CinemaEndLastShowcaseScreenshot_*.png", "100-清风影厅-全剧完结.png"),
    ("CinemaWatchManagerShowcaseScreenshot_*.png", "101-清风影厅-观看记录.png"),
]
for pat, name in mapping:
    refs = list(ref_dir.glob(pat))
    dst = album / name
    if len(refs) == 1 and dst.exists():
        data = dst.read_bytes(); h12 = hashlib.sha256(data).hexdigest()[:12]
        check(f"图册 {name} 与最终渲染同版并登记 SHA256", data == refs[0].read_bytes() and f"{name}\t{len(data)} bytes\t{h12}" in idx_text)
    else:
        check(f"图册 {name} 与最终渲染同版并登记 SHA256", False)

# 6. 公告 / CHANGELOG
ann = version_kt[version_kt.index("val ANNOUNCEMENTS = listOf("):]
check("新增 v55 观看记录中心公告并置顶在 v54 前", 'id = "v2_6_cinema_watch_center_2026_12_20"' in ann and ann.index("v2_6_cinema_watch_center_2026_12_20") < ann.index("v2_6_cinema_watch_progress_2026_12_20"))
check("公告覆盖跨频道继续观看/管理面板/已看标记/公版进度/直播最近观看", all(x in version_kt for x in [
    "观看记录中心", "最多 6 部", "本机最多保留 120 条进度与 40 部影片快照", "✓ 已看", "正在追 · N%",
    "继续播放 · N%", "最近观看", "直播本身不记录播放位置", "版本号仍为 2.6 / versionCode 26"]))
check("版本号仍为 2.6 / 26 且历史公告保留", 'const val NAME = "2.6"' in version_kt and "const val CODE = 26" in version_kt and "v2_6_cinema_watch_progress_2026_12_20" in version_kt and "v2_6_cinema_auto_next_2026_12_20" in version_kt)
check("CHANGELOG 追加第五十节 Round v55 并记录关键修复与验证", "## 五十、" in changelog and "Round v55" in changelog and "qf_cinema_v55_compile_final.log" in changelog and "qf_cinema_v55_final_shot.log" in changelog and "drawStopIndicator" in changelog)

for name, ok in checks:
    print(("PASS" if ok else "FAIL") + "  " + name)
print(f"RESULT: {sum(ok for _, ok in checks)}/{len(checks)} passed | previews={previews}")
if not all(ok for _, ok in checks):
    raise SystemExit(1)