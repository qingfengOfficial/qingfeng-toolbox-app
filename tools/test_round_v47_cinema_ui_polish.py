from pathlib import Path
import re

ROOT = Path(__file__).resolve().parents[1]
ui_path = ROOT / "app/src/main/java/com/toolbox/allinone/media/onlinecinema/CinemaHallUi.kt"
screen_path = ROOT / "app/src/main/java/com/toolbox/allinone/media/onlinecinema/OnlineCinemaScreen.kt"
version_path = ROOT / "app/src/main/java/com/toolbox/allinone/core/AppVersion.kt"
preview_path = ROOT / "app/src/screenshotTest/kotlin/com/toolbox/allinone/ui/preview/CinemaShowcaseScreenshotTest.kt"
changelog_path = ROOT / "CHANGELOG_v2.6.md"

ui = ui_path.read_text(encoding="utf-8")
screen = screen_path.read_text(encoding="utf-8")
version = version_path.read_text(encoding="utf-8")
preview = preview_path.read_text(encoding="utf-8")
changelog = changelog_path.read_text(encoding="utf-8") if changelog_path.exists() else ""

checks = []
def check(name, ok):
    checks.append((name, bool(ok)))

# 场景插画 2.0：六类构图 + 六套色板 + 确定性随机
check("兜底图仍默认不叠品牌/书名", "showBrand: Boolean = false" in ui and "showTitle: Boolean = false" in ui)
check("按片名 hash 分配场景与色板", "(seed / 7 + seed / 17) % 6" in ui and "palettes[(seed / 13) % palettes.size]" in ui)
check("确定性随机序列（LCG）驱动窗灯/星点", "rng = seed xor 0x5F3759DF" in ui and "rng = rng * 1664525 + 1013904223" in ui)
check("六套色板并存", all(c in ui for c in ["Color(0xFF041826)", "Color(0xFF120A2B)", "Color(0xFF031F1B)", "Color(0xFF1B0A15)", "Color(0xFF241106)", "Color(0xFF071B3A)"]))
check("场景 0 山湖暮色（远山/湖面倒影/松林）", "山湖暮色" in ui and "松林剪影" in ui and "midHill" in ui)
check("场景 1 都会夜景（探照光柱/楼群/窗灯）", "都会夜景" in ui and "探照光柱" in ui and "while (x < w)" in ui)
check("场景 2 海上日出（海平线/波光/帆船）", "海上日出" in ui and "val sail = Path()" in ui and "val hull = Path()" in ui)
check("场景 3 沙丘弯月（弯月/金字塔/流线沙丘）", "沙丘弯月" in ui and "val pyramid1 = Path()" in ui and "val duneNear = Path()" in ui)
check("场景 4 海岸灯塔（光束/灯塔/松林/夜海）", "海岸灯塔" in ui and "beamWide" in ui and "lampX" in ui and "drawArc" not in ui[ui.index("海岸灯塔"):ui.index("星环行星")])
check("场景 5 星环行星（星云/星环/行星/卫星）", "星环行星" in ui and "drawOval(" in ui and "drawArc(" in ui and "ringTop" in ui)
check("公共绘制辅助：光晕与星点", "val drawGlow:" in ui and "val scatterStars:" in ui)
check("弃用 quadraticBezierTo 已替换为 quadraticTo", "quadraticTo(" in ui and "quadraticBezierTo(" not in ui)
check("保留镜头暗角与底部压暗", "镜头暗角与底部压暗" in ui)

# 卡片与详情细节
check("网格卡与横滑卡元信息改「年份 · 来源」并回退公版 / CC", ui.count('film.provider.takeIf { it.isNotBlank() } ?: "公版 / CC"') >= 2)
check("网格卡横向元信息允许省略号", "fontSize = 10.sp,\n            maxLines = 1,\n            overflow = TextOverflow.Ellipsis," in ui)
check("详情标签行改图标 + 文字", all(x in ui for x in ["val detailTags = listOf(", '"正片" to Icons.Default.PlayArrow', '"公版片源" to Icons.Default.CheckCircle', '"CC 授权" to Icons.Default.Info', '"在线播放" to Icons.Default.LiveTv']) and "detailTags.forEach { (tag, icon) ->" in ui)

# 详情相关推荐
sig = ui[ui.index("fun CinemaFilmDetailContent("):ui.index("val scheme = MaterialTheme.colorScheme", ui.index("fun CinemaFilmDetailContent("))]
check("详情签名新增 relatedFilms/favorites/callbacks", all(x in sig for x in ["relatedFilms: List<CinemaFilm> = emptyList()", "relatedFavoriteIds: Set<String> = emptySet()", "resolvingRelatedId: String? = null", "onRelatedClick: (CinemaFilm) -> Unit", "onRelatedPlay: (CinemaFilm) -> Unit", "onRelatedFavorite: (CinemaFilm) -> Unit"]))
check("详情有「更多公版推荐」横滑架", '"更多公版推荐"' in ui and '"同年代优先 · ${relatedFilms.size} 部"' in ui and "films = relatedFilms" in ui)
check("相关推荐位于许可与来源卡之前", ui.index("更多公版推荐") < ui.index('"许可与来源"'))
check("详情仍保留播放/收藏/简介/许可外链/返回片库", all(x in ui for x in ['"立即播放"', '"剧情简介"', '"许可与来源"', '"查看许可来源 ↗"', '"返回片库"', "uriHandler.openUri(film.licenseUrl)"]))

# 页面接线
check("详情弹层按年代接近排序相关影片（排除当前、最多 6 部）", "films.filter { it.id != film.id }.sortedBy { other ->" in screen and "kotlin.math.abs(baseYear - otherYear)" in screen and ".take(6)" in screen)
check("详情按 film.id key 重置滚动位置", "key(film.id) {" in screen)
check("相关推荐传入收藏/解析态并接线切换/播放/收藏", all(x in screen for x in ["relatedFilms = relatedFilms", "relatedFavoriteIds = favoriteFilms.map { it.identifier }.toSet()", "resolvingRelatedId = resolvingFilm?.identifier", "onRelatedClick = { detailFilm = it }", "onRelatedPlay = {", "onRelatedFavorite = { toggleFavoriteFilm(it) }"]))
check("保留横屏 2 列网格与骨架 6 格", "films.chunked(2)" in screen and "favoriteFilms.chunked(2)" in screen and "CinemaSkeletonGrid(count = 6)" in screen)
check("保留 v45/v46 业务逻辑（不换向）", all(x in screen for x in ["selectedChannelName", "fun selectChannel(channel: CinemaChannel)", "filmRequestId", "fun loadFilms(", "fun playFilm(", "fun importPlaylistText(", "fun loadEpg()", "fun scanHealth(", "ModalBottomSheet("]))
check("直播控制台/频道卡/收藏分段未动", all(x in ui for x in ["fun CinemaLiveConsole(", "fun CinemaChannelCard(", "fun CinemaCollectionTabs(", "AnimatedVisibility(visible = expanded)"]))

# 预览
previews = re.findall(r'@Preview\(name = "([^"]+)"', preview)
check("仍为 6 张清风影厅截图", len(previews) == 6 and preview.count("@PreviewTest") == 6)
check("六个预览名保持不变", all(n in previews for n in ["清风影厅片库", "清风影厅直播", "清风影厅收藏", "清风影厅影片详情", "清风影厅暗色片库", "清风影厅片库加载"]))
check("详情预览高度 940dp 且接入相关推荐样例", 'name = "清风影厅影片详情", widthDp = 390, heightDp = 940' in preview and "relatedFilms = sampleFilms.drop(1).take(6)" in preview and 'relatedFavoriteIds = setOf("metropolis")' in preview)
check("片库预览仍两行两列并保留底部版权提示", "filmRow(listOf(sampleFilms[1], sampleFilms[2])" in preview and "filmRow(listOf(sampleFilms[3], sampleFilms[4])" in preview and "仅收录公版 / CC 标注影片" in preview)

# 公告/日志
ann = version[version.index("val ANNOUNCEMENTS = listOf("):]
check("新增 v47 场景与推荐增强公告并排在 v46 前", 'id = "v2_6_cinema_ui_polish_2026_12_19"' in ann and ann.index("v2_6_cinema_ui_polish_2026_12_19") < ann.index("v2_6_cinema_video_feel_2026_12_19"))
check("公告说明六类场景与相关推荐", "六类电影画面" in version and "更多公版推荐" in version and "播放逻辑保持不变" in version)
check("版本号冻结 2.6 / 26 且历史公告保留", 'const val NAME = "2.6"' in version and "const val CODE = 26" in version and "v2_6_cinema_video_feel_2026_12_19" in version and "v2_6_cinema_streaming_2026_12_19" in version and "v2_5_full_viewer_2026_12_14" in version)
check("CHANGELOG 追加第四十二节 Round v47", "## 四十二、" in changelog and "Round v47" in changelog and "场景插画 2.0" in changelog and "更多公版推荐" in changelog)

for name, ok in checks:
    print(("PASS" if ok else "FAIL") + "  " + name)
print(f"RESULT: {sum(ok for _, ok in checks)}/{len(checks)} passed | previews={previews}")
if not all(ok for _, ok in checks):
    raise SystemExit(1)