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

# 方向：去掉书封感，改横屏视频风；保留深夜蓝流媒体色板
check("保留 v45 深夜蓝/电光蓝色板", all(x in ui for x in ["Color(0xFF6EA8FF)", "Color(0xFF070B12)", "Color(0xFF111827)", "Color(0xFF2563EB)", "Color(0xFFF4F6FB)"]))
check("不再把大号书名与档案字标烘进海报", "公版典藏" not in ui and "QINGFENG\\nCINEMA" not in ui and "QINGFENG\\nARCHIVE" not in ui)
check("兜底图默认不显示品牌与大标题（纯场景缩略图）", "showBrand: Boolean = false" in ui and "showTitle: Boolean = false" in ui)
check("兜底图改电影场景：远山/天际线/窗灯/暗角/太阳光晕", all(x in ui for x in ["远山", "近景剪影：城市天际线与坡岸", "窗灯", "镜头暗角", "光晕与太阳", "薄雾横带", "水面/地面高光反射"]))
check("四套场景配色（暖金太阳/粉紫/青金/玫红）", all(x in ui for x in ["Color(0xFFFFD9A0)", "Color(0xFFFBCFE8)", "Color(0xFFFDE68A)", "Color(0xFFFFC4A3)"]))
check("删除竖向书封构图的大标题排版", "maxLines = if (dense) 3 else 4" not in ui and "fontSize = if (dense) 11.5.sp else 14.sp" not in ui)

# Hero：16:9 视频舞台
check("编辑推荐 Hero 改 16:9 横屏", "fun CinemaFeaturedCard(" in ui and "aspectRatio(16f / 9f)" in ui and "16f / 10f" not in ui)
check("Hero 保留编辑推荐/立即播放/详情/收藏/片源 loading", all(x in ui for x in ['"编辑推荐"', '"立即播放"', '"详情"', 'if (resolving) "取片源…" else "立即播放"', "BookmarkBorder"]))
check("Hero 收藏按钮移右上角玻璃圆钮", "Modifier.align(Alignment.TopEnd).padding(10.dp).size(34.dp)" in ui)

# 影片卡：横屏 16:9 缩略图 + 2 列
check("影片卡由 2:3 竖海报改 16:9 横屏视频缩略图", "fun CinemaFilmCard(" in ui and "aspectRatio(16f / 9f)" in ui and "aspectRatio(2f / 3f)" not in ui)
check("影片卡保留公版徽标/32dp 收藏/28dp 白色播放圆钮", all(x in ui for x in ['"公版"', ".size(32.dp)", ".size(28.dp)", "Color.White.copy(alpha = 0.92f)", '"播放 ${film.title}"']))
check("新增横滑视频卡 CinemaVideoCard（居中播放圆钮 + 底部标题）", "private fun CinemaVideoCard(" in ui and "Modifier.align(Alignment.Center).size(36.dp)" in ui and "Color.White.copy(alpha = 0.22f)" in ui)
check("热门推荐横滑架改 224dp 横屏视频卡", "CinemaVideoCard(" in ui and ".width(224.dp)" in ui and ".width(108.dp)" not in ui)

# 详情：播放器舞台，不再书封+小竖图
check("影片详情顶部改 16:9 播放器舞台", "fun CinemaFilmDetailContent(" in ui and "Box(Modifier.fillMaxWidth().aspectRatio(16f / 9f))" in ui and "height(236.dp)" not in ui)
check("详情舞台含居中 54dp 播放圆钮与正片标签", "Modifier.align(Alignment.Center).size(54.dp)" in ui and '"正片 · 公版片源"' in ui and '"公版 / CC 授权"' in ui)
check("详情去掉 64dp 竖向小海报与书封式标题叠层", ".width(64.dp)" not in ui and "aspectRatio(2f / 3f)" not in ui)
check("详情标题与元信息移到舞台下方", "fontSize = 22.sp" in ui and "listOf(\n                        film.year.takeIf { it.isNotBlank() },\n                        film.provider.takeIf { it.isNotBlank() },\n                        \"公版 / CC\",\n                    )" in ui)
check("详情含视频标签行：正片/公版片源/CC 授权/在线播放", all(x in ui for x in ['"正片"', '"公版片源"', '"CC 授权"', '"在线播放"']))
check("详情保留立即播放/收藏/剧情简介/许可与来源/外链/返回片库", all(x in ui for x in ['"立即播放"', '"剧情简介"', '"许可与来源"', '"查看许可来源 ↗"', '"返回片库"', "uriHandler.openUri(film.licenseUrl)"]))

# 骨架屏同步横屏
check("片库骨架改 2 列 16:9 视频卡（默认 6 格）", "fun CinemaSkeletonGrid(" in ui and "count: Int = 6" in ui and "(count + 1) / 2" in ui and "aspectRatio(16f / 9f)" in ui and "aspectRatio(2f / 3f)" not in ui)
check("Hero 骨架改 16:9 并带居中播放占位", "fun CinemaHeroSkeleton(" in ui and "aspectRatio(16f / 9f)" in ui and "Modifier.align(Alignment.Center)" in ui)

# 页面：2 列横屏网格
check("片库网格改 films.chunked(2) 与补位", "films.chunked(2)" in screen and "repeat(2 - row.size)" in screen and "films.chunked(3)" not in screen)
check("收藏影片网格改 favoriteFilms.chunked(2)", "favoriteFilms.chunked(2)" in screen and "favoriteFilms.chunked(3)" not in screen and "repeat(2 - row.size)" in screen)
check("加载骨架调用改为 count = 6", "CinemaSkeletonGrid(count = 6)" in screen and "CinemaSkeletonGrid(count = 9)" not in screen)
check("保留 v45 七频道/selectChannel/requestId/导入播放逻辑", all(x in screen for x in ["selectedChannelName", "fun selectChannel(channel: CinemaChannel)", "filmRequestId", "fun loadFilms(", "fun playFilm(", "fun importPlaylistText(", "fun loadEpg()", "fun scanHealth(", "ModalBottomSheet("]))
check("直播与收藏分段/EPG 折叠面板未回退", all(x in ui for x in ["fun CinemaLiveConsole(", "fun CinemaChannelCard(", "fun CinemaCollectionTabs(", "AnimatedVisibility(visible = expanded)"]))

# 预览
previews = re.findall(r'@Preview\(name = "([^"]+)"', preview)
check("仍为 6 张清风影厅截图", len(previews) == 6 and preview.count("@PreviewTest") == 6)
for name in ["清风影厅片库", "清风影厅直播", "清风影厅收藏", "清风影厅影片详情", "清风影厅暗色片库", "清风影厅片库加载"]:
    check("预览项存在：" + name, name in previews)
check("预览网格改两列并覆盖横屏横滑架", "repeat(2 - films.size)" in preview and "filmRow(listOf(sampleFilms[1], sampleFilms[2])" in preview and "filmRow(listOf(sampleFilms[3], sampleFilms[4])" in preview and "CinemaFilmRail(" in preview and "CinemaHeroSkeleton()" in preview and "CinemaSkeletonGrid(count = 6)" in preview)
check("预览详情仍使用固定有界容器避免嵌套滚动", "CinemaFilmDetailContent(" in preview and "Box(Modifier.fillMaxSize().padding(16.dp))" in preview)

# 公告/日志
ann = version[version.index("val ANNOUNCEMENTS = listOf("):]
check("新增 v46 横屏视频风公告并排在 v45 流媒体公告前", 'id = "v2_6_cinema_video_feel_2026_12_19"' in ann and ann.index("v2_6_cinema_video_feel_2026_12_19") < ann.index("v2_6_cinema_streaming_2026_12_19"))
check("公告说明横屏视频风与保留逻辑", "横屏视频风" in version and "16:9" in version and "2 列" in version and "播放逻辑保持不变" in version)
check("版本号冻结 2.6 / 26 且旧公告保留", 'const val NAME = "2.6"' in version and "const val CODE = 26" in version and "v2_6_cinema_streaming_2026_12_19" in version and "v2_5_full_viewer_2026_12_14" in version)
check("CHANGELOG 追加第四十一节 Round v46", "## 四十一、" in changelog and "Round v46" in changelog and "横屏视频风" in changelog)

for name, ok in checks:
    print(("PASS" if ok else "FAIL") + "  " + name)
print(f"RESULT: {sum(ok for _, ok in checks)}/{len(checks)} passed | previews={previews}")
if not all(ok for _, ok in checks):
    raise SystemExit(1)