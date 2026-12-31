from pathlib import Path
import hashlib
import re

ROOT = Path(__file__).resolve().parents[1]
base = ROOT / "app/src/main/java/com/toolbox/allinone"
watch_kt = (base / "media/onlinecinema/CinemaWatchStore.kt").read_text(encoding="utf-8")
session_kt = (base / "media/onlinecinema/CinemaPlaybackSession.kt").read_text(encoding="utf-8")
player_kt = (base / "media/onlinecinema/OnlineCinemaPlayerScreen.kt").read_text(encoding="utf-8")
screen_kt = (base / "media/onlinecinema/OnlineCinemaScreen.kt").read_text(encoding="utf-8")
hall_kt = (base / "media/onlinecinema/CinemaHallUi.kt").read_text(encoding="utf-8")
version_kt = (base / "core/AppVersion.kt").read_text(encoding="utf-8")
preview_kt = (ROOT / "app/src/screenshotTest/kotlin/com/toolbox/allinone/ui/preview/CinemaShowcaseScreenshotTest.kt").read_text(encoding="utf-8")
changelog = (ROOT / "CHANGELOG_v2.6.md").read_text(encoding="utf-8")

checks = []
def check(name, ok):
    checks.append((name, bool(ok)))

# 1. 进度模型与存储
check("CinemaWatchProgress 记录影片/线路/集数/URL/进度字段", all(x in watch_kt for x in [
    "data class CinemaWatchProgress(", "val filmIdentifier: String,", "val lineName: String = \"\",",
    "val episodeIndex: Int = 0,", "val episodeNumber: Int = 1,", "val episodeCount: Int = 1,",
    "val episodeUrl: String,", "val positionMs: Long = 0L,", "val durationMs: Long = 0L,",
    "val updatedAt: Long = 0L,"]))
check("进度比例、95% 完结判定与百分比计算", "val progressFraction: Float" in watch_kt and "(positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)" in watch_kt and "durationMs > 0L && positionMs >= durationMs * 95L / 100L" in watch_kt and "if (isCompleted) 100 else (progressFraction * 100f).roundToInt().coerceIn(0, 99)" in watch_kt)
check("徽标按多集/单集/完结/进度生成", all(x in watch_kt for x in [
    'episodeCount > 1 -> if (isCompleted && episodeIndex >= episodeCount - 1) "已看完" else "看到 ${displayEpisodeLabel}"',
    'isCompleted -> "已看完"', 'progressPercent > 0 -> "已看 ${progressPercent}%"', 'else -> "正片"']))
check("resolveWatchTarget 先 URL 再线路名+集号再索引 clamp", "fun resolveWatchTarget(film: CinemaFilm, watch: CinemaWatchProgress?): CinemaWatchTarget?" in watch_kt and "if (episodes[episodeIndex].url == watch.episodeUrl) return CinemaWatchTarget(lineIndex, episodeIndex)" in watch_kt and "val byName = lines.indexOfFirst { it.name == watch.lineName }" in watch_kt and "val byNumber = episodes.indexOfFirst { it.index == watch.episodeNumber }" in watch_kt and "watch.episodeIndex.coerceIn(0, episodes.lastIndex)" in watch_kt)
check("watchForFilm 与继续观看列表排序/去重/最多 6 部", "fun watchForFilm(film: CinemaFilm, watchByFilm: Map<String, CinemaWatchProgress>): CinemaWatchProgress?" in watch_kt and "watchByFilm[film.identifier]?.let { return it }" in watch_kt and "fun continueWatchingFilms(" in watch_kt and ".sortedByDescending { it.second.updatedAt }" in watch_kt and ".take(6)" in watch_kt)
check("CinemaWatchStore 本机持久化/120 条上限/URL 校验/同步写", all(x in watch_kt for x in [
    'const val PREFS = "qf_cinema_watch_v1"', 'const val KEY_PROGRESS = "film_progress"', "const val MAX = 120",
    "!OnlineCinemaRepository.isHttpUrl(url)", "@Synchronized\n    fun all()", "@Synchronized\n    fun save(", "@Synchronized\n    fun remove("]))

# 2. 会话与播放器
check("播放会话携带 filmIdentifier 与 resumePositionMs 且兼容旧调用", "val filmIdentifier: String = filmId," in session_kt and "val resumePositionMs: Long = 0L," in session_kt and "filmIdentifier: String = filmId," in session_kt and "resumePositionMs: Long = 0L," in session_kt and "filmIdentifier = filmIdentifier.ifBlank { filmId }," in session_kt and "resumePositionMs = resumePositionMs.coerceAtLeast(0L)," in session_kt)
check("播放器持有进度仓库并以会话续播位置初始化 pendingSeekMs", "val watchStore = remember(context) { CinemaWatchStore(context) }" in player_kt and "initialSession?.resumePositionMs?.takeIf { it > 0L }" in player_kt)
check("saveWatchProgress 组装完整线路/剧集/进度并写入仓库", "fun saveWatchProgress(session: CinemaPlaybackSession?, positionMs: Long, durationMs: Long)" in player_kt and "watchStore.save(" in player_kt and "episodeUrl = episode.url," in player_kt and "updatedAt = System.currentTimeMillis()," in player_kt)
check("15 秒循环、退出与切集/换线、片尾、重播都会写进度", player_kt.count("saveWatchProgress(") >= 6 and "if (currentSession != null) saveWatchProgress(currentSession, position, duration)" in player_kt and "saveWatchProgress(latestSession, exoPlayer.currentPosition, durationMs)" in player_kt and "saveWatchProgress(\n            updated," in player_kt and "saveWatchProgress(current, positionMs, durationMs)" in player_kt and "saveWatchProgress(activeSession, 0L, exoPlayer.duration.takeIf { it > 0L } ?: 0L)" in player_kt)
check("applyEpisodeSelection 保留/归零进度并同步保存", "val keepPositionMs = if (keepPosition && !live && exoPlayer.currentPosition > 0) exoPlayer.currentPosition else 0L" in player_kt and "pendingSeekMs = if (keepPositionMs > 0L) keepPositionMs.toInt() else -1" in player_kt and "if (keepPosition) keepPositionMs else 0L," in player_kt)

# 3. 片库 / 收藏 / 详情接线
check("屏幕维护 watchByFilm 并在 ON_RESUME 刷新", "val watchStore = remember(context) { CinemaWatchStore(context) }" in screen_kt and "var watchByFilm by remember { mutableStateOf(watchStore.byFilm()) }" in screen_kt and "if (event == Lifecycle.Event.ON_RESUME) {" in screen_kt and "watchByFilm = watchStore.byFilm()" in screen_kt)
check("resumeTargetFor 按解析目标取集数与未看完进度", "fun resumeTargetFor(film: CinemaFilm, requestedEpisode: CinemaCmsEpisode?): Pair<CinemaCmsEpisode?, Long>" in screen_kt and "val target = resolveWatchTarget(film, watch) ?: return null to 0L" in screen_kt and "if (episode.url == watch.episodeUrl && !watch.isCompleted) watch.positionMs else 0L" in screen_kt)
check("playFilm 传递影片标识与初始续播位置，并提供 playFilmWithWatch", "fun playFilm(film: CinemaFilm, episode: CinemaCmsEpisode? = null, initialPositionMs: Long = 0L)" in screen_kt and "filmIdentifier = film.identifier," in screen_kt and "resumePositionMs = initialPositionMs," in screen_kt and "fun playFilmWithWatch(film: CinemaFilm)" in screen_kt)
check("片库与收藏展示继续观看栏并全部改为续播入口", screen_kt.count("title = \"继续观看\"") == 2 and "val continueWatching = remember(films, watchByFilm) { continueWatchingFilms(films, watchByFilm) }" in screen_kt and "val continueWatchingFavorites = remember(favoriteFilms, watchByFilm) { continueWatchingFilms(favoriteFilms, watchByFilm) }" in screen_kt and "onPlay = { playFilmWithWatch(it) }" in screen_kt and "onPlay = { playFilmWithWatch(film) }" in screen_kt and "watch = watchForFilm(film, watchByFilm)," in screen_kt and "relatedWatchByFilm = watchByFilm," in screen_kt)
check("详情手动选集时仅同集未看完才续播", "val (_, resumeMs) = resumeTargetFor(film, episode)" in screen_kt and "playFilm(film, episode, resumeMs)" in screen_kt)

# 4. 卡片与详情视觉
check("新增追剧徽标与进度条组件", "private fun CinemaWatchBadge(watch: CinemaWatchProgress, modifier: Modifier = Modifier)" in hall_kt and "private fun CinemaWatchProgressLine(watch: CinemaWatchProgress, modifier: Modifier = Modifier)" in hall_kt and "watch.badgeLabel" in hall_kt and "progress = { watch.progressFraction }" in hall_kt and "Color(0xFF6EA8FF)" in hall_kt)
check("CinemaFilmCard 与 CinemaVideoCard 显示徽标+底部进度条", "watch: CinemaWatchProgress? = null," in hall_kt and hall_kt.count("CinemaWatchProgressLine(") >= 3 and hall_kt.count("CinemaWatchBadge(") >= 3)
check("CinemaFilmRail 透传 watchByFilm", "watchByFilm: Map<String, CinemaWatchProgress> = emptyMap()," in hall_kt and "watch = watchForFilm(film, watchByFilm)," in hall_kt)
check("详情按进度定位线路/集数并显示继续播放按钮", "val watchTarget = remember(film.id, watch?.updatedAt, watch?.episodeUrl)" in hall_kt and "resolveWatchTarget(film, watch)" in hall_kt and "mutableIntStateOf(watchTarget?.lineIndex ?: 0)" in hall_kt and "mutableIntStateOf(watchTarget?.episodeIndex ?: 0)" in hall_kt and "\"继续播放$episodePart$percentPart\"" in hall_kt and "selectedWatch.durationMs > 0L" in hall_kt and "watch: CinemaWatchProgress? = null," in hall_kt and "relatedWatchByFilm: Map<String, CinemaWatchProgress> = emptyMap()," in hall_kt)

# 5. 预览 / 图册
previews = re.findall(r'@Preview\(name = "([^"]+)"', preview_kt)
check("清风影厅预览保持 11 张", len(previews) == 11 and preview_kt.count("@PreviewTest") == 11)
check("样例进度 35%/62% 与四张新高度预览", "positionMs = 840_000L," in preview_kt and "durationMs = 2_400_000L," in preview_kt and "positionMs = 3_720_000L," in preview_kt and "durationMs = 6_000_000L," in preview_kt and 'name = "清风影厅片库", widthDp = 390, heightDp = 1340' in preview_kt and 'name = "清风影厅收藏", widthDp = 390, heightDp = 792' in preview_kt and 'name = "清风影厅暗色片库", widthDp = 390, heightDp = 1020' in preview_kt and 'name = "清风影厅接口", widthDp = 390, heightDp = 1296' in preview_kt)
check("片库/收藏/暗色/接口预览加入继续观看架，接口详情传入进度", preview_kt.count("watchByFilm = sampleWatchByFilm") >= 4 and "watch = sampleWatchByFilm[sampleApiSeries.identifier]," in preview_kt and "relatedWatchByFilm = sampleWatchByFilm," in preview_kt)
ref_dir = ROOT / "app/src/screenshotTestDebug/reference/com/toolbox/allinone/ui/preview/CinemaShowcaseScreenshotTestKt"
ref_files = sorted(ref_dir.glob("*.png"))
album = ROOT.parent / "界面设计图-v2.6"
idx_text = (album / "索引.txt").read_text(encoding="utf-8")
check("参考目录只保留 11 张最新图且无旧高度残留", len(ref_files) == 11 and not (ref_dir / "CinemaLibraryShowcaseScreenshot_清风影厅片库_c38f6f9f_0.png").exists() and not (ref_dir / "CinemaFavoritesShowcaseScreenshot_清风影厅收藏_3c3dfcb5_0.png").exists() and not (ref_dir / "CinemaLibraryDarkShowcaseScreenshot_清风影厅暗色片库_c5b43e77_0.png").exists() and not (ref_dir / "CinemaApiShowcaseScreenshot_清风影厅接口_e883c988_0.png").exists())
check("图册索引保持 103 行且 90–100 齐全", len(idx_text.splitlines()) == 103 and all(f"{n}-清风影厅-" in idx_text for n in range(90, 101)))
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
check("新增 v54 继续观看公告并置顶在 v53 前", 'id = "v2_6_cinema_watch_progress_2026_12_20"' in ann and ann.index("v2_6_cinema_watch_progress_2026_12_20") < ann.index("v2_6_cinema_auto_next_2026_12_20"))
check("公告说明继续观看/徽标/详情续播/写入时机/完结判定", all(x in version_kt for x in ["继续观看与剧集进度", "最多 6 部", "继续播放 第3集 · 35%", "每 15 秒", "≥95% 视为已看完", "与收藏相互独立", "版本号仍为 2.6 / versionCode 26"]))
check("版本号仍为 2.6 / 26 且历史公告保留", 'const val NAME = "2.6"' in version_kt and "const val CODE = 26" in version_kt and "v2_6_cinema_auto_next_2026_12_20" in version_kt and "v2_6_cinema_player_episodes_2026_12_20" in version_kt)
check("CHANGELOG 追加第四十九节 Round v54", "## 四十九、" in changelog and "Round v54" in changelog and "继续观看" in changelog and "CinemaWatchStore.kt" in changelog)

for name, ok in checks:
    print(("PASS" if ok else "FAIL") + "  " + name)
print(f"RESULT: {sum(ok for _, ok in checks)}/{len(checks)} passed | previews={previews}")
if not all(ok for _, ok in checks):
    raise SystemExit(1)
