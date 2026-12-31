from pathlib import Path
import re

ROOT = Path(__file__).resolve().parents[1]
ui_path = ROOT / "app/src/main/java/com/toolbox/allinone/media/onlinecinema/CinemaHallUi.kt"
screen_path = ROOT / "app/src/main/java/com/toolbox/allinone/media/onlinecinema/OnlineCinemaScreen.kt"
video_path = ROOT / "app/src/main/java/com/toolbox/allinone/media/VideoCenterScreen.kt"
version_path = ROOT / "app/src/main/java/com/toolbox/allinone/core/AppVersion.kt"
preview_path = ROOT / "app/src/screenshotTest/kotlin/com/toolbox/allinone/ui/preview/CinemaShowcaseScreenshotTest.kt"

ui = ui_path.read_text(encoding="utf-8")
screen = screen_path.read_text(encoding="utf-8")
video = video_path.read_text(encoding="utf-8")
version = version_path.read_text(encoding="utf-8")
preview = preview_path.read_text(encoding="utf-8")

checks = []
def check(name, ok):
    checks.append((name, bool(ok)))

# 视觉系统文件与色板
check("新建清风影厅独立视觉系统文件", ui_path.exists() and len(ui.splitlines()) > 1200)
check("三枚票根页签枚举为 片库/直播/收藏", all(x in ui for x in ['LIBRARY("片库")', 'LIVE("直播")', 'FAVORITES("收藏")']))
check("暖金明暗色板：暗色琥珀金 #E8B56C", 'Color(0xFFE8B56C)' in ui and 'darkColorScheme(' in ui and 'lightColorScheme(' in ui)
check("暖调明暗底色：墨色 #100E0C 与象牙 #F4EEE4", 'Color(0xFF100E0C)' in ui and 'Color(0xFFF4EEE4)' in ui and 'Color(0xFFFFFBF4)' in ui)
for component in [
    "CinemaHallMasthead", "CinemaSearchField", "CinemaCategoryRail", "CinemaFilterChip",
    "CinemaPosterArtwork", "CinemaPosterBox", "CinemaFeaturedCard", "CinemaFilmCard",
    "CinemaSectionHeader", "CinemaNoticeBar", "CinemaErrorCard", "CinemaLoadMoreButton",
    "CinemaSkeletonGrid", "CinemaLiveConsole", "CinemaPlaylistStrip", "CinemaCollectionTabs",
    "CinemaChannelCard", "CinemaHealthChip", "CinemaFilmDetailContent",
]:
    check("视觉组件存在：" + component, ("fun " + component + "(") in ui)
check("主卡含胶片上下齿孔与放映机光束", "胶片齿孔：上下两条边" in ui and "放映机光束" in ui and "drawRoundRect" in ui)
check("主卡含片盘标记与日期标签", "drawCircle(color = CinemaHeroGold" in ui and "cinemaDateLabel()" in ui and "月" in ui and "日 · " in ui)
check("兜底海报四套配色 + 衬线片名 + 档案字标", "val palettes = listOf(" in ui and "FontFamily.Serif" in ui and "QINGFENG\\nARCHIVE" in ui)
check("片库卡片使用兜底海报时隐藏档案字标避免公版徽标叠字", "showBrand: Boolean = true" in ui and "CinemaPosterBox(film, Modifier.matchParentSize(), showBrand = false)" in ui)
check("影片卡：公版徽标/书签 40dp/金色播放 38dp", '"公版"' in ui and ".size(40.dp)" in ui and ".size(38.dp)" in ui and "CinemaHeroGold" in ui)
check("详情弹层含简介/许可与来源/开始放映/加入片单/返回片库", all(x in ui for x in ["FEATURE PRESENTATION", "剧情简介", "许可与来源", "开始放映", "加入片单", "查看许可来源", "返回片库"]))
check("直播控制台含三入口与可折叠节目单面板", all(x in ui for x in ['"链接导入"', '"粘贴 M3U"', '"本地文件"', '"节目单与巡检"', "AnimatedVisibility(visible = expanded)", '"EPG 节目单"', '"频道巡检"', "巡检当前"]))
check("频道卡含序号/首字兜底台标/健康胶囊/节目进度/收藏播放", all(x in ui for x in ['"%02d".format(index + 1)', 'channel.name.trim().take(1)', "CinemaHealthChip", "下一档", ".height(3.dp)", "取消收藏频道", "播放 "]))
check("空态提示：暂无节目单文案压缩为单行", "暂无节目单 · 可在上方加载 EPG" in ui and "可加载 XMLTV" not in ui)
check("收藏页分段切换 影片 N / 频道 N", '"films" to "影片 $filmCount"' in ui and '"channels" to "频道 $channelCount"' in ui)
check("预览/截图环境搜索框不挂真实 IME 输入框", "LocalInspectionMode.current" in ui and "避免 layoutlib 为 IME 光标反复布局" in ui)
check("废弃图标改用 AutoMirrored 版本", "Icons.AutoMirrored.Filled.ArrowForward" in ui and "Icons.AutoMirrored.Filled.PlaylistPlay" in ui and "Icons.Default.ArrowForward" not in ui)
check("删除废弃的旧列表组件与排序别名", "fun FilmCard(" not in ui and "fun ChannelRow(" not in ui and "fun formatEpgClock(" not in ui)

# 页面接线
check("放映厅页面使用独立暖金色板而非旧视频紫色", "MaterialTheme(colorScheme = cinemaColorScheme(LocalThemeDark.current))" in screen and "videoColorScheme" not in screen)
check("页面改为 CinemaHallTab 并保留旧 TabRow 清理", "CinemaHallTab.valueOf(selectedTab)" in screen and "TabRow(" not in screen and "enum class CinemaTab" not in screen)
check("片库页接入主卡/搜索/分类/本周放映/两列海报/加载更多", all(x in screen for x in ["CinemaHallMasthead(", "CinemaFeaturedCard(", "CinemaCategoryRail(", "CinemaFilmCard(", "CinemaLoadMoreButton(", "CinemaSkeletonGrid("]))
check("直播页接入控制台/片单条/筛选/频道卡与健康测速", all(x in screen for x in ["CinemaLiveConsole(", "CinemaPlaylistStrip(", "CinemaFilterChip(", "CinemaChannelCard(", "onProbe = { probe(channel) }"]))
check("收藏页接入分段切换并复用影片/频道卡片", "CinemaCollectionTabs(" in screen and 'favoritePane == "films"' in screen and "收藏影片" in screen and "收藏频道" in screen and "favoritePane = it" in screen)
check("影片详情使用 ModalBottomSheet 底部弹层", "ModalBottomSheet(" in screen and "CinemaFilmDetailContent(" in screen and "detailFilm = film" in screen)
check("底部弹层仅在有选中影片时展示", "detailFilm?.let" in screen and "onDismiss = { detailFilm = null }" in screen)
check("直播工具默认折叠且状态可保存", "var showLiveTools by rememberSaveable { mutableStateOf(false) }" in screen and "expanded = showLiveTools" in screen)
check("收藏分段默认影片且状态可保存", 'var favoritePane by rememberSaveable { mutableStateOf("films") }' in screen)
check("空态/错误重试/通知条均接入", "QfEmptyPanel(" in screen and "CinemaErrorCard(" in screen and "CinemaNoticeBar(" in screen)
check("保留片库加载/播放器/频道播放/导入/EPG/巡检逻辑函数", all(x in screen for x in ["fun loadFilms(", "fun openPlayer(", "fun playFilm(", "fun openChannel(", "fun importPlaylistText(", "fun importPlaylistUrl(", "fun loadEpg()", "fun scanHealth(", "fun probe("]))
check("保留导入 URL/粘贴 M3U/删除片单三个确认弹窗逻辑", "showUrlDialog" in screen and "showPasteDialog" in screen and "playlistToDelete" in screen and "AlertDialog(" in screen)
check("独立路由顶栏品牌为 清风影厅 并保留刷新", 'title = { Text("清风影厅") }' in screen and "loadFilms(true)" in screen)
check("嵌入影视顶栏文案统一为 影视 / 放映收藏", 'VideoTab.CINEMA -> "影视"' in video and 'VideoTab.CINEMA -> "公版片库、IPTV 直播与放映收藏"' in video)

# 预览脚手架
previews = re.findall(r'@Preview\(name = "([^"]+)"', preview)
check("预览脚手架包含 6 张清风影厅截图", len(previews) == 6 and preview.count("@PreviewTest") == 6)
for name in ["清风影厅片库", "清风影厅直播", "清风影厅收藏", "清风影厅影片详情", "清风影厅暗色片库", "清风影厅片库加载"]:
    check("预览项存在：" + name, name in previews)
check("预览包裹 ToolboxTheme 明暗两套色板", "cinemaColorScheme(false)" in preview and "cinemaColorScheme(true)" in preview and "cinemaLightTour" in preview and "cinemaDarkTour" in preview)
check("预览详情不嵌套外层 verticalScroll", "CinemaFilmDetailContent(" in preview and preview.index("fun CinemaFilmDetailShowcaseScreenshot()") < preview.index("CinemaFilmDetailContent(") and "Box(Modifier.fillMaxSize().padding(16.dp))" in preview)
check("预览高度按内容收紧去掉底部大留白", 'heightDp = 700' in preview and 'heightDp = 610' in preview and 'heightDp = 1360' in preview and 'heightDp = 1120' in preview and 'heightDp = 830' in preview)

# 公告
ann = version[version.index("val ANNOUNCEMENTS = listOf("):]
check("新增清风影厅公告并置顶", 'id = "v2_6_cinema_hall_2026_12_19"' in ann and ann.index("v2_6_cinema_hall_2026_12_19") < ann.index("v2_6_yunshu_share_2026_12_19") and "清风影厅影视界面重做" in version)
check("公告保留版本号冻结 2.6/26 与说明", 'const val NAME = "2.6"' in version and "const val CODE = 26" in version and "版本号仍为 2.6 / versionCode 26" in version and "播放逻辑保持不变" in version)

for name, ok in checks:
    print(("PASS" if ok else "FAIL") + "  " + name)
print(f"RESULT: {sum(ok for _, ok in checks)}/{len(checks)} passed | previews={previews}")
if not all(ok for _, ok in checks):
    raise SystemExit(1)