from pathlib import Path
import hashlib
import re

ROOT = Path(__file__).resolve().parents[1]
base = ROOT / "app/src/main/java/com/toolbox/allinone"
session_kt = (base / "media/onlinecinema/CinemaPlaybackSession.kt").read_text(encoding="utf-8")
player_kt = (base / "media/onlinecinema/OnlineCinemaPlayerScreen.kt").read_text(encoding="utf-8")
screen_kt = (base / "media/onlinecinema/OnlineCinemaScreen.kt").read_text(encoding="utf-8")
main_kt = (base / "ui/MainScreen.kt").read_text(encoding="utf-8")
version_kt = (base / "core/AppVersion.kt").read_text(encoding="utf-8")
preview_kt = (ROOT / "app/src/screenshotTest/kotlin/com/toolbox/allinone/ui/preview/CinemaShowcaseScreenshotTest.kt").read_text(encoding="utf-8")
changelog = (ROOT / "CHANGELOG_v2.6.md").read_text(encoding="utf-8")

checks = []
def check(name, ok):
    checks.append((name, bool(ok)))

# 1. 会话 / 数据源纯逻辑
check("新增 CinemaPlayerSource / CinemaPlaybackSession 数据类", "data class CinemaPlayerSource(" in session_kt and "data class CinemaPlaybackSession(" in session_kt and "fun sourceFor(lineIndex: Int = activeLineIndex, episodeIndex: Int = this.episodeIndex): CinemaPlayerSource?" in session_kt)
check("canPick 在线路>1 或集数>1 时为真", "val canPick: Boolean" in session_kt and "get() = lines.size > 1 || lines.any { it.episodes.size > 1 }" in session_kt)
check("buildCinemaPlaybackSession 清洗 http/https、限 6×500", "fun buildCinemaPlaybackSession(" in session_kt and "lines.take(6).mapIndexedNotNull" in session_kt and "OnlineCinemaRepository.isHttpUrl(it.url)" in session_kt and ".take(500)" in session_kt and "indexedLines.firstOrNull { it.first == activeLineIndex }" in session_kt)
check("buildCinemaPlayerSource 主线路在前并复用同集换线规则", "fun buildCinemaPlayerSource(" in session_kt and "add(target.url, activeLine.name)" in session_kt and "line.episodes.firstOrNull { it.index == target.index }?.url" in session_kt and "?: line.episodes.getOrNull(activePosition)?.url" in session_kt and "urls.size >= OnlineCinemaRepository.MAX_CHANNEL_LINES || urls.contains(clean)" in session_kt)
check("底部线路标签使用真实线路名", "labels += label.ifBlank { \"线路 ${urls.size}\" }" in session_kt and "line.name.ifBlank { \"线路 ${originalIndex + 1}\" }" in session_kt)
check("cinemaEpisodeShortLabel 正片/短标题/第N集规则", "if (episodeCount <= 1) return \"正片\"" in session_kt and "title.length <= 6" in session_kt and "return \"第${number}集\"" in session_kt)
check("cinemaPlayerTitleFor 正片不加后缀", "fun cinemaPlayerTitleFor(" in session_kt and "if (label.isNotBlank() && label != \"正片\") \"$filmTitle · $label\" else filmTitle" in session_kt)
check("会话仓库最多保留12个并同步安全读写", "const val MAX_SESSIONS = 12" in session_kt and "@Synchronized\n    fun put(" in session_kt and "@Synchronized\n    fun get(" in session_kt and "sessions.remove(oldest)" in session_kt)

# 2. 详情 -> 导航 -> 播放器
open_player = screen_kt[screen_kt.index("fun openPlayer("):screen_kt.index("fun openChannel(")]
check("openPlayer 支持可选 seriesKey 并拼到路由", "fun openPlayer(url: String, title: String, live: Boolean, seriesKey: String = \"\")" in open_player and 'val seriesPart = if (seriesKey.isNotBlank()) "&series=$seriesKey" else ""' in open_player and 'live=$live$seriesPart' in open_player)
play = screen_kt[screen_kt.index("fun playFilm("):screen_kt.index("fun importPlaylistText(")]
check("playFilm 构建会话、存仓并带 seriesKey 打开播放器", "buildCinemaPlaybackSession(" in play and "CinemaPlaybackSessionStore.put(it)" in play and "openPlayer(payload, playerTitle, live = false, seriesKey = seriesKey)" in play and "session?.sourceFor()?.urls.orEmpty()" in play)
check("playFilm 标题由会话当前集生成", "cinemaPlayerTitleFor(" in play and "episode = session.activeEpisode" in play)
check("MainScreen 路由声明 series 参数并传给播放器", '?token={token}&title={title}&live={live}&series={series}' in main_kt and 'androidx.navigation.navArgument("series") { defaultValue = "" }' in main_kt and 'encodedSeries = entry.arguments?.getString("series").orEmpty()' in main_kt)
check("播放器签名兼容旧调用（encodedSeries 默认空）", "encodedSeries: String = \"\"," in player_kt and "fun OnlineCinemaPlayerScreen(" in player_kt)

# 3. 播放器内选集与线路名
check("播放器从内存仓库读取会话并建立可恢复状态", "CinemaPlaybackSessionStore.get(encodedSeries)" in player_kt and "rememberSaveable(encodedSeries)" in player_kt and "var episodeDrawerOpen by rememberSaveable" in player_kt and "buildCinemaPlayerSource(it.lines, catalogLineIndex, catalogEpisodeIndex)" in player_kt)
check("切集/切线路保留或重置进度的入口", "fun applyEpisodeSelection(targetLineIndex: Int, targetEpisodeIndex: Int, keepPosition: Boolean)" in player_kt and "pendingSeekMs = if (keepPosition && !live && exoPlayer.currentPosition > 0)" in player_kt and "else {\n            -1\n        }" in player_kt and "seekHint = if (keepPosition) \"已切换 $lineName\"" in player_kt)
check("播放器底栏新增选集入口并显示当前集", "if (urls.size > 1 || hasEpisodePicker)" in player_kt and "onClick = { episodeDrawerOpen = true }" in player_kt and '"选集 · $currentEpisodeLabel"' in player_kt and "Icons.AutoMirrored.Filled.PlaylistPlay" in player_kt)
check("底部线路胶囊显示真实线路名与点播蓝高亮", "lineLabels.getOrElse(index) { \"线路 ${index + 1}\" }" in player_kt and "val accent = if (live) Color(0xFFFF8A80) else Color(0xFF6EA8FF)" in player_kt)
check("自动失败提示与副标题使用当前线路名", 'val sourceSummary = when {' in player_kt and 'urls.size > 1 -> "$currentSourceLabel · ${sourceIndex + 1}/${urls.size} 线路"' in player_kt and 'val failedLabel = lineLabels.getOrElse(sourceIndex) { "线路 ${sourceIndex + 1}" }' in player_kt and "DisposableEffect(exoPlayer, sourceSet)" in player_kt)
check("抽屉切线路优先同集号否则同位置并保留进度", "targetLine.episodes.indexOfFirst { it.index == episode.index }.takeIf { it >= 0 }" in player_kt and "session.episodeIndex.coerceIn(0, (targetLine.episodes.size - 1).coerceAtLeast(0))" in player_kt and "applyEpisodeSelection(targetLineIndex, targetEpisodeIndex, keepPosition = true)" in player_kt)
check("抽屉点集数关闭抽屉并从该集开头播放", "episodeDrawerOpen = false\n                        applyEpisodeSelection(session.activeLineIndex, targetEpisodeIndex, keepPosition = false)" in player_kt)
check("返回键优先关闭选集抽屉", "when {\n            episodeDrawerOpen -> episodeDrawerOpen = false" in player_kt and "else -> navController.popBackStack()" in player_kt)
check("抽屉含线路胶囊、5列懒加载网格与选中播放中标识", "internal fun CinemaPlayerEpisodeDrawer(" in player_kt and '"选集 · $filmTitle"' in player_kt and "GridCells.Fixed(5)" in player_kt and "LazyVerticalGrid(" in player_kt and "heightIn(min = 52.dp, max = 276.dp)" in player_kt and '"播放中"' in player_kt and 'contentDescription = "关闭选集"' in player_kt)
check("抽屉点空白处/关闭按钮可收起", player_kt.count("onClick = onDismiss,") >= 2 and 'onDismiss = { episodeDrawerOpen = false },' in player_kt and "CinemaPlayerEpisodeDrawer(" in player_kt)

# 4. 预览 / 图册
previews = re.findall(r'@Preview\(name = "([^"]+)"', preview_kt)
check("清风影厅预览扩为 9 张", len(previews) == 9 and preview_kt.count("@PreviewTest") == 9 and "清风影厅播放器选集" in previews)
check("新增 390×620 播放器选集预览并复用抽屉组件", 'name = "清风影厅播放器选集", widthDp = 390, heightDp = 620' in preview_kt and "CinemaPlayerEpisodeDrawer(" in preview_kt and "activeLineIndex = 0" in preview_kt and "activeEpisodeIndex = 2" in preview_kt and "sampleApiSeries.cmsLines" in preview_kt)
ref_dir = ROOT / "app/src/screenshotTestDebug/reference/com/toolbox/allinone/ui/preview/CinemaShowcaseScreenshotTestKt"
ref_files = sorted(ref_dir.glob("*.png"))
check("参考目录仅保留9张最新图且无旧参数hash残留", len(ref_files) == 9 and not any("768c7584" in f.name for f in ref_files) and len(list(ref_dir.glob("CinemaPlayerEpisodes*.png"))) == 1)
album = ROOT.parent / "界面设计图-v2.6"
idx_text = (album / "索引.txt").read_text(encoding="utf-8")
check("图册索引扩为101行且98与渲染图同版", len(idx_text.splitlines()) == 101)
ref_ep = list(ref_dir.glob("CinemaPlayerEpisodesShowcaseScreenshot_*.png"))
album_ep = album / "98-清风影厅-播放器选集.png"
if len(ref_ep) == 1 and album_ep.exists():
    data = album_ep.read_bytes()
    h12 = hashlib.sha256(data).hexdigest()[:12]
    check("图册98字节/哈希与最终选集预览一致", data == ref_ep[0].read_bytes() and f"98-清风影厅-播放器选集.png\t{len(data)} bytes\t{h12}" in idx_text)
else:
    check("图册98字节/哈希与最终选集预览一致", False)
ref_live = list(ref_dir.glob("CinemaLiveShowcaseScreenshot_*.png"))
album_live = album / "91-清风影厅-直播.png"
if len(ref_live) == 1 and album_live.exists():
    dl = album_live.read_bytes(); hl = hashlib.sha256(dl).hexdigest()[:12]
    check("直播91随重渲染同步到图册与索引", dl == ref_live[0].read_bytes() and f"91-清风影厅-直播.png\t{len(dl)} bytes\t{hl}" in idx_text)
else:
    check("直播91随重渲染同步到图册与索引", False)

# 5. 公告 / 日志
ann = version_kt[version_kt.index("val ANNOUNCEMENTS = listOf("):]
check("新增 v52 播放器选集公告并置顶在 v51 前", 'id = "v2_6_cinema_player_episodes_2026_12_20"' in ann and ann.index("v2_6_cinema_player_episodes_2026_12_20") < ann.index("v2_6_cinema_episode_picker_2026_12_20"))
check("公告说明播放器选集/真实线路名/同集换线/内存会话", all(x in version_kt for x in ["播放器内选集", "选集 · 第N集", "真实线路名", "保持同一集", "内存会话", "版本号仍为 2.6 / versionCode 26"]))
check("版本号仍为 2.6 / 26 且保留 v51/v50 公告", 'const val NAME = "2.6"' in version_kt and "const val CODE = 26" in version_kt and "v2_6_cinema_episode_picker_2026_12_20" in version_kt and "v2_6_cinema_voyage_api_2026_12_19" in version_kt)
check("CHANGELOG 追加第四十七节 Round v52", "## 四十七、" in changelog and "Round v52" in changelog and "播放器" in changelog and "选集抽屉" in changelog)

for name, ok in checks:
    print(("PASS" if ok else "FAIL") + "  " + name)
print(f"RESULT: {sum(ok for _, ok in checks)}/{len(checks)} passed | previews={previews}")
if not all(ok for _, ok in checks):
    raise SystemExit(1)
