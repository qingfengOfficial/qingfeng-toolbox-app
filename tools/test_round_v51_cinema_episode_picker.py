from pathlib import Path
import hashlib
import re

ROOT = Path(__file__).resolve().parents[1]
models_path = ROOT / "app/src/main/java/com/toolbox/allinone/media/onlinecinema/OnlineCinemaModels.kt"
ui_path = ROOT / "app/src/main/java/com/toolbox/allinone/media/onlinecinema/CinemaHallUi.kt"
screen_path = ROOT / "app/src/main/java/com/toolbox/allinone/media/onlinecinema/OnlineCinemaScreen.kt"
version_path = ROOT / "app/src/main/java/com/toolbox/allinone/core/AppVersion.kt"
preview_path = ROOT / "app/src/screenshotTest/kotlin/com/toolbox/allinone/ui/preview/CinemaShowcaseScreenshotTest.kt"
changelog_path = ROOT / "CHANGELOG_v2.6.md"

models = models_path.read_text(encoding="utf-8")
ui = ui_path.read_text(encoding="utf-8")
screen = screen_path.read_text(encoding="utf-8")
version = version_path.read_text(encoding="utf-8")
preview = preview_path.read_text(encoding="utf-8")
changelog = changelog_path.read_text(encoding="utf-8")

checks = []
def check(name, ok):
    checks.append((name, bool(ok)))

# 1. 数据模型
check("新增 CinemaCmsEpisode 与 CinemaCmsLine", "data class CinemaCmsEpisode(" in models and "data class CinemaCmsLine(" in models and "val episodes: List<CinemaCmsEpisode> = emptyList()" in models)
check("CinemaFilm 新增 cmsLines 且旧字段默认兼容", "val cmsLines: List<CinemaCmsLine> = emptyList()" in models and "val sourceKind: String = \"archive\"" in models and "val playUrls: List<String> = emptyList()" in models)
check("cmsDisplayLines 优先剧集树并在旧数据下回退直链线路", "val cmsDisplayLines: List<CinemaCmsLine>" in models and "val tree = cmsLines.filter { it.episodes.isNotEmpty() }" in models and 'name = "线路 ${index + 1}"' in models and 'CinemaCmsEpisode(index = 1, title = "正片", url = url)' in models)
check("提供 cmsLineCount / cmsEpisodeCount", "val cmsLineCount: Int get() = cmsDisplayLines.size" in models and "val cmsEpisodeCount: Int get() = cmsDisplayLines.maxOfOrNull { it.episodes.size } ?: 0" in models)

# 2. 收藏持久化
store = models[models.index("class CinemaFavoriteStore("):models.index("class IptvStore(")]
check("收藏读取 cmsLines 并校验 http/https 与上限", "cmsLines = readCmsLines(item)" in store and "readCmsLines(item: JSONObject)" in store and 'url.startsWith("http://") || url.startsWith("https://")' in store and "minOf(lines.length(), MAX_CMS_LINES)" in store and "minOf(rawEpisodes.length(), MAX_CMS_EPISODES)" in store)
check("收藏写回 cmsLines 并限制 6 线路 × 500 集", '.put("cmsLines", cmsLinesJson(film.cmsLines))' in store and "private fun cmsLinesJson(" in store and "const val MAX_CMS_LINES = 6" in store and "const val MAX_CMS_EPISODES = 500" in store)
check("旧收藏无 cmsLines 时回退空列表", 'item.optJSONArray("cmsLines") ?: return emptyList()' in store)

# 3. 映射与详情选择器
mapping = screen[screen.index("private fun VideoEntry.toCinemaFilm()"):]
check("映射保留完整线路/剧集树并清洗数据", "val mappedLines = cmsLines.take(6).mapIndexedNotNull" in mapping and "CinemaCmsEpisode(" in mapping and "distinctBy { it.url }" in mapping and "cmsLines = mappedLines" in mapping)
check("首集直链从映射后的线路生成", "mappedLines.forEach { line -> line.episodes.firstOrNull()?.url?.let { add(it) } }" in mapping and ".take(OnlineCinemaRepository.MAX_CHANNEL_LINES)" in mapping)

picker = ui[ui.index("private fun cmsEpisodeLabel("):ui.index("@Composable\nfun CinemaFilmDetailContent(")]
check("新增选集与线路面板与集数标签", "private fun cmsEpisodeLabel(" in picker and "private fun CinemaCmsPicker(" in picker and '"选集与线路"' in picker and "条线路 · " in picker and "正片" in picker)
check("线路胶囊显示线路名与选中标识", "lines.forEachIndexed { index, line ->" in picker and "line.name.ifBlank { \"线路 ${index + 1}\" }" in picker and "Icons.Default.CheckCircle" in picker and "onSelectLine(index)" in picker)
check("剧集 5 列网格、高亮选中与每行补齐", "visibleEpisodes.chunked(5)" in picker and "flatIndex = rowIndex * 5 + columnIndex" in picker and "flatIndex == activeEpisodeIndex" in picker and "repeat(5 - rowEpisodes.size) { Spacer(Modifier.weight(1f)) }" in picker)
check("超过 15 集先折叠并展示展开全部", "episodes.take(15)" in picker and "episodes.size > 15 && !episodesExpanded" in picker and '"展开全部 ${episodes.size} 集"' in picker and "onExpandEpisodes" in picker)

detail_start = ui.index("@Composable\nfun CinemaFilmDetailContent(")
detail = ui[detail_start:]
check("详情播放回调带所选剧集", "onPlay: (CinemaCmsEpisode?) -> Unit," in detail and "onClick = { onPlay(selectedEpisode) }" in detail and detail.count("onClick = { onPlay(selectedEpisode) }") == 2)
check("详情用 rememberSaveable 保存线路/集数/展开状态", "var selectedLineIndex by rememberSaveable(film.id) { mutableIntStateOf(0) }" in detail and "var selectedEpisodeIndex by rememberSaveable(film.id) { mutableIntStateOf(0) }" in detail and "var episodesExpanded by rememberSaveable(film.id) { mutableStateOf(false) }" in detail)
check("只在线路>1 或集数>1 时显示选集面板", "val showEpisodePicker = displayLines.isNotEmpty() && (displayLines.size > 1 || activeEpisodes.size > 1)" in detail and "if (showEpisodePicker) {" in detail and detail.index("if (showEpisodePicker) {") < detail.index('if (film.description.isNotBlank()) {'))
check("切线路重置集数与折叠状态，选集更新当前集", "onSelectLine = { index ->\n                        selectedLineIndex = index\n                        selectedEpisodeIndex = 0\n                        episodesExpanded = false\n                    }" in detail and "onSelectEpisode = { index -> selectedEpisodeIndex = index }" in detail)
check("主按钮按所选集显示并播放", 'film.isCmsSource && activeEpisodes.size > 1 && selectedEpisodeLabel != null -> "播放 $selectedEpisodeLabel"' in detail and "playButtonLabel" in detail)
check("CMS 舞台与标签适配剧集与线路数", 'if (film.cmsEpisodeCount > 1) "剧集 · 接口片源" else "正片 · 接口片源"' in detail and 'if (film.cmsEpisodeCount > 1) "剧集" else "正片"' in detail and '("${film.cmsLineCount.coerceAtLeast(1)} 条线路" to Icons.Default.Info)' in detail and '("${film.cmsEpisodeCount} 集" to Icons.AutoMirrored.Filled.PlaylistPlay)' in detail)
_cms_tag_start = detail.index("val detailTags = if (film.isCmsSource) {")
_cms_tags = detail[_cms_tag_start:detail.index("} else {", _cms_tag_start)]
check("CMS 标签不再包含会溢出的在线播放冗余项", '"CMS 接口" to Icons.Default.SettingsEthernet' in _cms_tags and '"在线播放" to Icons.Default.LiveTv' not in _cms_tags)

# 4. 播放与换线
play = screen[screen.index("fun playFilm("):screen.index("fun importPlaylistText(")]
check("playFilm 接收所选剧集并以其为主线路", "fun playFilm(film: CinemaFilm, episode: CinemaCmsEpisode? = null)" in play and "episode?.url?.takeIf(OnlineCinemaRepository::isHttpUrl)" in play and "activeLine?.episodes?.getOrNull(episodePosition)?.url" in play)
check("同集备份按集号匹配其他线路并保留位置回退", "val selectedEpisodeNumber = episode?.index" in play and "line.episodes.firstOrNull { it.index == selectedEpisodeNumber }?.url" in play and "?: line.episodes.getOrNull(episodePosition)?.url" in play)
check("播放载荷去重校验并封顶 5 条线路", "(listOfNotNull(primaryUrl) + sameEpisodeLines)" in play and ".filter(OnlineCinemaRepository::isHttpUrl)" in play and ".distinct()" in play and ".take(OnlineCinemaRepository.MAX_CHANNEL_LINES)" in play)
check("播放器标题附带所选集名（正片除外）", 'if (episodeLabel.isNotBlank() && episodeLabel != "正片")' in play and '"${film.title} · $episodeLabel"' in play)
check("详情弹层把所选剧集传给 playFilm", "onPlay = { episode ->\n                            detailFilm = null\n                            playFilm(film, episode)\n                        }," in screen)

# 5. 预览与图册
previews = re.findall(r'@Preview\(name = "([^"]+)"', preview)
check("清风影厅预览仍为 8 张", len(previews) == 8 and preview.count("@PreviewTest") == 8 and "清风影厅接口详情" in previews)
check("接口详情预览高度 1232dp 并使用 18 集双线路样例", 'name = "清风影厅接口详情", widthDp = 390, heightDp = 1232' in preview and "private val sampleApiSeries = CinemaFilm(" in preview and preview.count("(1..18).map") == 2 and "film = sampleApiSeries" in preview)
check("样例包含线路名/集标题与 3 线路电影", 'CinemaCmsLine("如意线路"' in preview and 'CinemaCmsLine("量子线路"' in preview and "sampleApiFilms[0]" in preview)
check("旧详情预览仍为 940dp 且回调带占位参数", 'name = "清风影厅影片详情", widthDp = 390, heightDp = 940' in preview and preview.count("onPlay = { _ -> },") == 2)
album = ROOT.parent / "界面设计图-v2.6"
ref_detail = list((ROOT / "app/src/screenshotTestDebug/reference/com/toolbox/allinone/ui/preview/CinemaShowcaseScreenshotTestKt").glob("CinemaApiDetailShowcaseScreenshot_*.png"))
album_detail = album / "97-清风影厅-接口详情.png"
index_text = (album / "索引.txt").read_text(encoding="utf-8")
if album_detail.exists() and len(ref_detail) == 1:
    data = album_detail.read_bytes()
    h12 = hashlib.sha256(data).hexdigest()[:12]
    check("图册97与最终渲染同版并登记索引哈希", data == ref_detail[0].read_bytes() and f"97-清风影厅-接口详情.png\t{len(data)} bytes\t{h12}" in index_text)
else:
    check("图册97与最终渲染同版并登记索引哈希", False)
check("参考目录保留 8 张且图册索引 100 行", len(list((ROOT / "app/src/screenshotTestDebug/reference/com/toolbox/allinone/ui/preview/CinemaShowcaseScreenshotTestKt").glob("*.png"))) == 8 and len(index_text.splitlines()) == 100)

# 6. 公告与日志
ann = version[version.index("val ANNOUNCEMENTS = listOf("):]
check("新增 v51 剧集选集公告并置顶在 v50 前", 'id = "v2_6_cinema_episode_picker_2026_12_20"' in ann and ann.index("v2_6_cinema_episode_picker_2026_12_20") < ann.index("v2_6_cinema_voyage_api_2026_12_19"))
check("公告说明选集面板/展开全部/同集换线/收藏持久化", all(x in version for x in ["选集与线路", "展开全部", "同集线路", "6 条线路 × 500 集", "版本号仍为 2.6 / versionCode 26"]))
check("版本号冻结 2.6 / 26 且历史公告保留", 'const val NAME = "2.6"' in version and "const val CODE = 26" in version and "v2_6_cinema_voyage_api_2026_12_19" in version and "v2_5_full_viewer_2026_12_14" in version)
check("CHANGELOG 追加第四十六节 Round v51", "## 四十六、" in changelog and "Round v51" in changelog and "选集与线路" in changelog and "同集" in changelog)

for name, ok in checks:
    print(("PASS" if ok else "FAIL") + "  " + name)
print(f"RESULT: {sum(ok for _, ok in checks)}/{len(checks)} passed | previews={previews}")
if not all(ok for _, ok in checks):
    raise SystemExit(1)
