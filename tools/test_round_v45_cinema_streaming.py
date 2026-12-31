from pathlib import Path
import re

ROOT = Path(__file__).resolve().parents[1]
ui_path = ROOT / "app/src/main/java/com/toolbox/allinone/media/onlinecinema/CinemaHallUi.kt"
screen_path = ROOT / "app/src/main/java/com/toolbox/allinone/media/onlinecinema/OnlineCinemaScreen.kt"
video_path = ROOT / "app/src/main/java/com/toolbox/allinone/media/VideoCenterScreen.kt"
version_path = ROOT / "app/src/main/java/com/toolbox/allinone/core/AppVersion.kt"
preview_path = ROOT / "app/src/screenshotTest/kotlin/com/toolbox/allinone/ui/preview/CinemaShowcaseScreenshotTest.kt"
changelog_path = ROOT / "CHANGELOG_v2.6.md"

ui = ui_path.read_text(encoding="utf-8")
screen = screen_path.read_text(encoding="utf-8")
video = video_path.read_text(encoding="utf-8")
version = version_path.read_text(encoding="utf-8")
preview = preview_path.read_text(encoding="utf-8")
changelog = changelog_path.read_text(encoding="utf-8") if changelog_path.exists() else ""

checks = []
def check(name, ok):
    checks.append((name, bool(ok)))

# 流媒体色板：深夜蓝 + 银幕黑 + 电光蓝，替换 v44 暖金放映单
check("清风影厅独立视觉系统仍为独立文件", ui_path.exists() and len(ui.splitlines()) > 900)
check("暗色色板：电光蓝 #6EA8FF / 背景 #070B12 / 卡面 #111827", all(x in ui for x in ["Color(0xFF6EA8FF)", "Color(0xFF070B12)", "Color(0xFF111827)", "darkColorScheme("]))
check("亮色色板：主题蓝 #2563EB / 底色 #F4F6FB / 白卡 #FFFFFF", all(x in ui for x in ["Color(0xFF2563EB)", "Color(0xFFF4F6FB)", "Color(0xFFFFFFFF)", "lightColorScheme("]))
check("移除 v44 暖金与胶片配色", all(x not in ui for x in ["0xFFE8B56C", "0xFF100E0C", "0xFFF4EEE4", "0xFFFFFBF4", "CinemaHeroGold"]))

# 频道与页签
check("页签枚举三频道：推荐/直播/收藏", all(x in ui for x in ['LIBRARY("推荐")', 'LIVE("直播")', 'FAVORITES("收藏")']))
check("新增流媒体频道枚举含 7 个频道", "enum class CinemaChannel(" in ui and all(x in ui for x in [
    'RECOMMEND("推荐", CinemaHallTab.LIBRARY, CinemaCategory.FEATURE)',
    'FEATURE("电影", CinemaHallTab.LIBRARY, CinemaCategory.FEATURE)',
    'TV("剧集", CinemaHallTab.LIBRARY, CinemaCategory.TV)',
    'ANIMATION("动画", CinemaHallTab.LIBRARY, CinemaCategory.ANIMATION)',
    'DOCUMENTARY("纪录片", CinemaHallTab.LIBRARY, CinemaCategory.DOCUMENTARY)',
    'LIVE("直播", CinemaHallTab.LIVE, null)',
    'FAVORITES("收藏", CinemaHallTab.FAVORITES, null)',
]))
check("删除旧分类横条组件", "fun CinemaCategoryRail(" not in ui and "CinemaCategoryRail(" not in screen)

for component in [
    "CinemaHallMasthead", "CinemaSearchField", "CinemaFilterChip",
    "CinemaPosterArtwork", "CinemaPosterBox", "CinemaFeaturedCard", "CinemaFilmCard",
    "CinemaFilmRail", "CinemaSectionHeader", "CinemaNoticeBar", "CinemaErrorCard",
    "CinemaLoadMoreButton", "CinemaSkeletonGrid", "CinemaHeroSkeleton", "CinemaLiveConsole",
    "CinemaPlaylistStrip", "CinemaCollectionTabs", "CinemaChannelCard", "CinemaHealthChip",
    "CinemaFilmDetailContent",
]:
    check("视觉组件存在：" + component, ("fun " + component + "(") in ui)

# 刊头 / 搜索 / 海报
check("刊头：蓝色渐变播放标 + 清风影厅 + 公版 CC 胶囊", all(x in ui for x in ["清风影厅", "公版 · CC", "DateLabel", "Brush.linearGradient(listOf(scheme.primary, scheme.secondary))"]))
check("刊头：日期 · N 部影片 · N 个直播频道", '"$dateLabel · $libraryCount 部影片 · $liveCount 个直播频道"' in ui)
check("频道标签选中时主题色加粗并带 18dp 下划线", "if (active) 15.5.sp else 14.sp" in ui and ".width(18.dp)" in ui and ".height(3.dp)" in ui and "if (active) scheme.primary else Color.Transparent" in ui)
check("搜索框：胶囊圆角 50、46dp 高、蓝色搜索图标与圆形按钮", "RoundedCornerShape(50)" in ui and ".height(46.dp)" in ui and "Icons.Default.Search" in ui and "Icons.AutoMirrored.Filled.ArrowForward" in ui)
check("预览/截图环境搜索框不挂真实 IME 输入框", "LocalInspectionMode.current" in ui and "避免 layoutlib 为 IME 光标反复布局" in ui)
check("兜底海报四套冷色渐变", all(x in ui for x in ["Color(0xFF1D4ED8)", "Color(0xFF5B21B6)", "Color(0xFF0E7490)", "Color(0xFF9D174D)"]))
check("兜底海报：光晕圆环 + 斜光带 + 半透明播放三角 + 新字标", "QINGFENG\\nCINEMA" in ui and "drawCircle(" in ui and "Stroke(" in ui and "drawPath(play" in ui)
check("移除旧胶片齿孔与衬线字标", all(x not in ui for x in ["胶片齿孔", "drawRoundRect", "FontFamily.Serif", "QINGFENG\\nARCHIVE"]))
check("海报支持 showBrand/showTitle 开关（Hero 用无字底板）", "showBrand: Boolean = true" in ui and "showTitle: Boolean = true" in ui and "showBrand = false" in ui and "showTitle = false" in ui)

# 推荐 Hero / 影片卡 / 横滑架
check("Hero 主卡：16:10 满宽 + 编辑推荐玻璃胶囊 + 立即播放 + 详情", all(x in ui for x in ["16f / 10f", '"编辑推荐"', '"立即播放"', '"详情"', "CinemaBackdropBox("]))
check("Hero 主卡支持取片源 loading 与收藏", 'if (resolving) "取片源…" else "立即播放"' in ui and "CircularProgressIndicator(" in ui and "Icons.Default.BookmarkBorder" in ui)
check("影片卡：2:3 圆角 14dp + 公版徽标 + 36dp 收藏 + 30dp 主题色播放", all(x in ui for x in ["2f / 3f", "RoundedCornerShape(14.dp)", '"公版"', ".size(36.dp)", ".size(30.dp)", "onPlay != null"]))
check("影片卡底部渐变与标题年份两行信息", "height(46.dp)" in ui and "FontWeight.SemiBold" in ui and '"公版 / CC"' in ui and "12.5.sp" in ui and "10.sp" in ui)
check("横滑片架空：CinemaFilmRail 108dp 卡片", "fun CinemaFilmRail(" in ui and ".width(108.dp)" in ui and "horizontalScroll(rememberScrollState())" in ui)
check("分区标题：17sp 标题 + 10.5sp 副标题 + 右侧主题色动作（无竖线）", "17.sp" in ui and "10.5.sp" in ui and "actionLabel" in ui and "scheme.primary" in ui)
check("骨架屏：3 列 9 格 + 16:10 Hero 骨架", "fun CinemaSkeletonGrid(" in ui and "fun CinemaHeroSkeleton(" in ui and "16f / 10f" in ui and '"正在加载片库…"' in ui)

# 直播 / 收藏 / 详情
check("直播控制台：蓝色渐变头 + 三入口 + 折叠节目单面板", all(x in ui for x in ['"直播中心"', '"链接导入"', '"粘贴 M3U"', '"本地文件"', '"节目单与巡检"', '"EPG 节目单"', '"频道巡检"', "AnimatedVisibility(visible = expanded)", "Brush.linearGradient(listOf(scheme.primary, scheme.secondary))"]))
check("频道卡：序号/首字台标/健康胶囊/EPG 进度/收藏/播放", all(x in ui for x in ['"%02d".format(index + 1)', "channel.name.trim().take(1)", "CinemaHealthChip", "下一档", ".height(3.dp)", "取消收藏频道", "播放 "]))
check("线路可用绿色 #34D399 与空节目单文案", "Color(0xFF34D399)" in ui and "暂无节目单 · 可在上方加载 EPG" in ui)
check("收藏分段胶囊：影片 N / 频道 N", 'listOf("films" to "影片 $filmCount", "channels" to "频道 $channelCount")' in ui and "RoundedCornerShape(50)" in ui)
check("片单条：我的片单 + 16dp 圆角横滑卡", '"我的片单"' in ui and "RoundedCornerShape(16.dp)" in ui and "AutoMirrored.Filled.PlaylistPlay" in ui)
check("详情弹层：236dp 顶部 Hero + 公版 CC 授权角标 + 64dp 小海报", all(x in ui for x in ["height(236.dp)", '"公版 / CC 授权"', ".width(64.dp)", "22.sp"]))
check("详情弹层含立即播放/收藏/剧情简介/许可与来源/外链/返回片库", all(x in ui for x in ['"立即播放"', '"剧情简介"', '"许可与来源"', '"查看许可来源 ↗"', '"返回片库"', "uriHandler.openUri(film.licenseUrl)"]))
check("废弃图标改用 AutoMirrored 版本", "Icons.AutoMirrored.Filled.ArrowForward" in ui and "Icons.AutoMirrored.Filled.PlaylistPlay" in ui and "Icons.Default.ArrowForward" not in ui)

# 页面接线
check("页面状态改为 selectedChannelName + 派生 selectedChannel/tab", "selectedChannelName" in screen and "CinemaChannel.valueOf(selectedChannelName)" in screen and "val tab = selectedChannel.tab" in screen and "selectedTab" not in screen)
check("新增 selectChannel 并复用 loadFilms/toggleFavoriteFilm", "fun selectChannel(channel: CinemaChannel)" in screen and "fun toggleFavoriteFilm(film: CinemaFilm)" in screen and "loadFilms(true, query = filmQuery, cat = target)" in screen)
check("片库请求带 requestId 防止分类切换竞态", "filmRequestId" in screen and "if (requestId != filmRequestId) return@launch" in screen and "if (filmLoading && !reset) return" in screen)
check("片库页接入刊头/搜索/Hero 骨架/推荐 Hero/热门推荐横滑/3 列海报/加载更多", all(x in screen for x in ["CinemaHallMasthead(", "CinemaSearchField(", "CinemaHeroSkeleton()", "CinemaFeaturedCard(", "CinemaFilmRail(", "CinemaFilmCard(", "films.chunked(3)", "CinemaLoadMoreButton("]))
check("推荐频道显示热门推荐横滑架，其他频道显示对应片库标题", 'selectedChannel == CinemaChannel.RECOMMEND' in screen and '"热门推荐"' in screen and '"为你推荐"' in screen and '${selectedChannel.label}片库' in screen)
check("收藏影片网格改 3 列并复用 toggleFavoriteFilm", "favoriteFilms.chunked(3)" in screen and "repeat(3 - row.size)" in screen and "favoriteFilms.chunked(2)" not in screen)
check("空态按钮按频道切换直播/推荐", "selectChannel(CinemaChannel.RECOMMEND)" in screen and "selectChannel(CinemaChannel.LIVE)" in screen)
check("保留片库/播放器/频道/导入/EPG/巡检逻辑函数与弹窗", all(x in screen for x in ["fun loadFilms(", "fun openPlayer(", "fun playFilm(", "fun openChannel(", "fun importPlaylistText(", "fun importPlaylistUrl(", "fun loadEpg()", "fun scanHealth(", "fun probe(", "showUrlDialog", "showPasteDialog", "playlistToDelete", "AlertDialog(", "ModalBottomSheet("]))
check("独立路由顶栏品牌为 清风影厅 并保留刷新；嵌入顶栏文案不变", 'title = { Text("清风影厅") }' in screen and 'VideoTab.CINEMA -> "影视"' in video and 'VideoTab.CINEMA -> "公版片库、IPTV 直播与放映收藏"' in video)

# 预览脚手架
previews = re.findall(r'@Preview\(name = "([^"]+)"', preview)
check("预览脚手架包含 6 张清风影厅截图", len(previews) == 6 and preview.count("@PreviewTest") == 6)
for name in ["清风影厅片库", "清风影厅直播", "清风影厅收藏", "清风影厅影片详情", "清风影厅暗色片库", "清风影厅片库加载"]:
    check("预览项存在：" + name, name in previews)
check("预览包裹 ToolboxTheme 明暗两套色板", "cinemaColorScheme(false)" in preview and "cinemaColorScheme(true)" in preview and "cinemaLightTour" in preview and "cinemaDarkTour" in preview)
check("预览使用新频道枚举并覆盖横滑架/Hero 骨架", "CinemaChannel.RECOMMEND" in preview and "CinemaChannel.LIVE" in preview and "CinemaChannel.FAVORITES" in preview and "CinemaFilmRail(" in preview and "CinemaHeroSkeleton()" in preview and "CinemaCategoryRail" not in preview)
check("预览详情不嵌套外层 verticalScroll", "CinemaFilmDetailContent(" in preview and "Box(Modifier.fillMaxSize().padding(16.dp))" in preview)

# 公告与日志
ann = version[version.index("val ANNOUNCEMENTS = listOf("):]
check("新增流媒体版式公告并置顶在 v44 放映单公告之前", 'id = "v2_6_cinema_streaming_2026_12_19"' in ann and "v2_6_cinema_streaming_2026_12_19" in ann and "v2_6_cinema_hall_2026_12_19" in ann and ann.index("v2_6_cinema_streaming_2026_12_19") < ann.index("v2_6_cinema_hall_2026_12_19"))
check("公告说明流媒体版式与保留播放逻辑", "流媒体版式" in version and "推荐 / 电影 / 剧集 / 动画 / 纪录片" in version and "播放逻辑保持不变" in version)
check("版本号冻结 2.6 / 26 且旧公告 ID 保持不变", 'const val NAME = "2.6"' in version and "const val CODE = 26" in version and 'v2_5_full_viewer_2026_12_14' in version)
check("CHANGELOG 追加第四十节 Round v45", "## 四十、" in changelog and "Round v45" in changelog and "流媒体版式" in changelog)

for name, ok in checks:
    print(("PASS" if ok else "FAIL") + "  " + name)
print(f"RESULT: {sum(ok for _, ok in checks)}/{len(checks)} passed | previews={previews}")
if not all(ok for _, ok in checks):
    raise SystemExit(1)