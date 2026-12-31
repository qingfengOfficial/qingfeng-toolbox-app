from pathlib import Path
import re

ROOT = Path(__file__).resolve().parents[1]
presets_path = ROOT / "app/src/main/java/com/toolbox/allinone/media/VoyageVideoApiPresets.kt"
models_path = ROOT / "app/src/main/java/com/toolbox/allinone/media/onlinecinema/OnlineCinemaModels.kt"
ui_path = ROOT / "app/src/main/java/com/toolbox/allinone/media/onlinecinema/CinemaHallUi.kt"
screen_path = ROOT / "app/src/main/java/com/toolbox/allinone/media/onlinecinema/OnlineCinemaScreen.kt"
version_path = ROOT / "app/src/main/java/com/toolbox/allinone/core/AppVersion.kt"
preview_path = ROOT / "app/src/screenshotTest/kotlin/com/toolbox/allinone/ui/preview/CinemaShowcaseScreenshotTest.kt"
changelog_path = ROOT / "CHANGELOG_v2.6.md"

presets = presets_path.read_text(encoding="utf-8")
models = models_path.read_text(encoding="utf-8")
ui = ui_path.read_text(encoding="utf-8")
screen = screen_path.read_text(encoding="utf-8")
version = version_path.read_text(encoding="utf-8")
preview = preview_path.read_text(encoding="utf-8")
changelog = changelog_path.read_text(encoding="utf-8")

checks = []
def check(name, ok):
    checks.append((name, bool(ok)))

# 1. Voyage 16 条 HTTPS 预设与只读 VideoApiSource
entries = re.findall(r'VoyageVideoApiPreset\("([^"]+)", "([^"]+)", "(https://[^"]+)"\)', presets)
check("Voyage 预设仍为 16 条 HTTPS AppleCMS 接口", len(entries) == 16 and all(e[2].endswith('/api.php/provide/vod') for e in entries))
check("16 个 key 唯一且保留原域名", len({e[0] for e in entries}) == 16 and all(x in presets for x in ["cj.rytvapi.com", "bycj.rytvapi.com", "bfzyapi.com", "pg.cttv.vip", "www.ysxq.cc", "jszyapi.com", "api.wujinapi.com", "caiji.xgzyapi.com", "cj.lzcaiji.com", "cj.lziapi.com", "caiji.dyttzyapi.com", "api.ffzyapi.com", "api.guangsuapi.com", "api.maoyanapi.top", "360zy.com"]))
check("预设提供 presets()/sources() 且 sources 为只读 VideoApiSource", "data class VoyageVideoApiPreset(" in presets and "fun presets(): List<VoyageVideoApiPreset> = entries" in presets and "internal fun sources(): List<VideoApiSource> = entries.map" in presets and 'id = "voyage:${preset.key}"' in presets and 'name = "Voyage·${preset.name}"' in presets and 'kind = "CMS"' in presets)
check("批量导入文本格式保持不变", 'fun asImportText(): String = entries.joinToString("\\n") { "${it.name},${it.endpoint},CMS" }' in presets and "fun count(): Int = entries.size" in presets)

# 2. 数据模型与收藏持久化
check("CinemaFilm 新增 sourceKind/playUrls 与 isCmsSource", 'val sourceKind: String = "archive"' in models and "val playUrls: List<String> = emptyList()" in models and 'val isCmsSource: Boolean get() = sourceKind == "cms"' in models)
check("旧收藏反序列化默认 archive/空直链", 'sourceKind = item.optString("sourceKind", "archive")' in models and 'item.optJSONArray("playUrls")' in models and 'minOf(urls.length(), 6)' in models)
check("收藏写回 sourceKind 与 playUrls", '.put("sourceKind", film.sourceKind)' in models and '.put("playUrls", JSONArray(film.playUrls.take(6)))' in models)

# 3. 影厅频道与接口选择条
check("新增 API 接口频道", 'API("接口", CinemaHallTab.LIBRARY, null)' in ui)
rail = ui[ui.index("data class CinemaApiSourceOption("):ui.index("fun CinemaFilmCard(")]
check("新增 CinemaApiSourceRail 接口选择条", "fun CinemaApiSourceRail(" in rail and "CinemaApiSourceOption" in rail and '"全部接口"' in rail and "Voyage 视频接口" in rail and "Voyage 1.0.17 内置 CMS 模板" in rail)
check("接口选择条声明第三方不托管与来源授权", "第三方接口不托管" in rail and "片源由提供方返回" in rail and "请确认来源授权" in rail)
check("刊头新增接口计数并压缩 8 频道间距", "val apiCount = counts[CinemaChannel.API] ?: 0" in ui and "$apiCount 接口" in ui and "Arrangement.spacedBy(7.dp)" in ui and "horizontal = 3.dp, vertical = 5.dp" in ui and "公版 · 接口" in ui)

# 4. 接口卡片与详情适配
check("卡片角标按接口片源显示「接口」", ui.count('if (film.isCmsSource) "接口" else "公版"') == 2)
check("推荐与卡片元信息使用在线接口", 'if (film.isCmsSource) "在线接口" else "公版 / CC"' in ui and 'if (film.isCmsSource) "在线接口" else "公版 / CC"' in ui)
check("详情顶栏与舞台角标适配 CMS", 'val shortProvider = film.provider.substringBefore(" / ").substringBefore(" · ").trim().ifBlank { "视频接口" }' in ui and '"$shortProvider · CMS"' in ui and '"正片 · 接口片源"' in ui)
check("详情标签新增 CMS 接口与多线路数", '"CMS 接口" to Icons.Default.SettingsEthernet' in ui and '"${film.playUrls.size.coerceAtLeast(1)} 条线路"' in ui)
check("详情推荐与来源卡适配 CMS", '"更多同类推荐"' in ui and '"来源说明"' in ui and "片源由第三方 CMS 接口提供，本应用不托管视频内容" in ui)

# 5. 页面数据加载、切换、播放
check("页面引入 Voyage 预设与聚合搜索", all(x in screen for x in ["import com.toolbox.allinone.media.VoyageVideoApiPresets", "import com.toolbox.allinone.media.searchVideoSources", "import com.toolbox.allinone.media.mergeVideoSearchEntries"]))
load = screen[screen.index("fun loadApiFilms("):screen.index("fun toggleFavoriteFilm(")]
check("loadApiFilms 支持全部/单接口与关键词分页", "VoyageVideoApiPresets.sources()" in load and 'apiSourceKey.isBlank()' in load and "searchVideoSources(selectedSources, keyword, targetPage)" in load and "mergeVideoSearchEntries(" in load and "filmPage = targetPage" in load)
check("接口部分失败可出片、全部失败才报错", "val successes = search.filter { it.ok }" in load and "if (successes.isEmpty())" in load and "接口全部请求失败" in load)
check("selectChannel 接入接口频道并切回公版强制重载", 'if (channel == CinemaChannel.API)' in screen and "loadApiFilms(true)" in screen and "if (changed || filmsAreApi)" in screen and "filmsAreApi = false" in screen)
check("接口频道选择切换时重置并重新加载", "apiSourceKey = key" in screen and "films = emptyList()" in screen and "loadApiFilms(true)" in screen)
check("playFilm 对 CMS 直接播放直链且不走 resolveFilm", 'if (film.isCmsSource) {' in screen and "JSONArray(directUrls).toString()" in screen and "openPlayer(payload, film.title, live = false)" in screen and "interface没有返回" not in screen and "接口没有返回可播放地址" in screen)
check("首次进入与顶部刷新按当前频道分支", "if (selectedChannel == CinemaChannel.API) loadApiFilms(true) else loadFilms(true)" in screen and "if (isApiChannel) {\n                                loadApiFilms(true)" in screen)
check("搜索、错误重试、加载更多、空态与底部说明按接口区分", screen.count("if (isApiChannel) loadApiFilms(") >= 3 and 'if (isApiChannel) "接口暂时没有返回影片" else "片库暂时没有结果"' in screen and "片源由第三方 CMS 接口返回，本应用不托管视频；请确认你有权访问该来源" in screen)
check("VideoEntry 映射为 CMS CinemaFilm 并收集各线路首集", "private fun VideoEntry.toCinemaFilm(): CinemaFilm" in screen and 'sourceKind = "cms"' in screen and "cmsLines.forEach { line -> line.episodes.firstOrNull()?.url?.let { add(it) } }" in screen and ".filter { it.startsWith(\"http://\", true) || it.startsWith(\"https://\", true) }" in screen and ".take(OnlineCinemaRepository.MAX_CHANNEL_LINES)" in screen)

# 6. 预览与图册
previews = re.findall(r'@Preview\(name = "([^"]+)"', preview)
check("清风影厅预览扩展为 8 张", len(previews) == 8 and preview.count("@PreviewTest") == 8 and "清风影厅接口" in previews and "清风影厅接口详情" in previews)
check("接口预览高度 1068/894 并含接口样例", 'name = "清风影厅接口", widthDp = 390, heightDp = 1068' in preview and 'name = "清风影厅接口详情", widthDp = 390, heightDp = 894' in preview and "sampleApiFilms" in preview and 'sourceKind = "cms"' in preview and "VoyageVideoApiPresets.presets()" in preview)
check("核心 6 张原高度未变", all(x in preview for x in ['name = "清风影厅片库", widthDp = 390, heightDp = 1112', 'name = "清风影厅直播", widthDp = 390, heightDp = 990', 'name = "清风影厅收藏", widthDp = 390, heightDp = 572', 'name = "清风影厅影片详情", widthDp = 390, heightDp = 940', 'name = "清风影厅暗色片库", widthDp = 390, heightDp = 799', 'name = "清风影厅片库加载", widthDp = 390, heightDp = 852']))
album = ROOT.parent / "界面设计图-v2.6"
check("图册新增 96 接口与 97 接口详情并登记索引", (album / "96-清风影厅-接口.png").exists() and (album / "97-清风影厅-接口详情.png").exists() and "96-清风影厅-接口.png" in (album / "索引.txt").read_text(encoding="utf-8") and "97-清风影厅-接口详情.png" in (album / "索引.txt").read_text(encoding="utf-8"))

# 7. 公告与日志
ann = version[version.index("val ANNOUNCEMENTS = listOf("):]
check("新增 v50 Voyage 接口公告并置顶在 v49 前", 'id = "v2_6_cinema_voyage_api_2026_12_19"' in ann and ann.index("v2_6_cinema_voyage_api_2026_12_19") < ann.index("v2_6_cinema_lottie_2026_12_19"))
check("公告如实说明 16 条接口、直链多线路与第三方不托管", all(x in version for x in ["Voyage 1.0.17 内置的 16 个 HTTPS CMS 视频接口", "接口」频道", "全部接口", "直接使用接口返回的直链", "本应用不托管视频"]))
check("版本号冻结 2.6 / 26 且历史公告保留", 'const val NAME = "2.6"' in version and "const val CODE = 26" in version and "v2_6_cinema_lottie_2026_12_19" in version and "v2_5_full_viewer_2026_12_14" in version)
check("CHANGELOG 追加第四十五节 Round v50", "## 四十五、" in changelog and "Round v50" in changelog and "Voyage" in changelog and "接口" in changelog)

for name, ok in checks:
    print(("PASS" if ok else "FAIL") + "  " + name)
print(f"RESULT: {sum(ok for _, ok in checks)}/{len(checks)} passed | previews={previews}")
if not all(ok for _, ok in checks):
    raise SystemExit(1)
