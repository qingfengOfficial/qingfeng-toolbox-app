from pathlib import Path
import re

ROOT = Path(__file__).resolve().parents[1]
ui_path = ROOT / "app/src/main/java/com/toolbox/allinone/media/onlinecinema/CinemaHallUi.kt"
screen_path = ROOT / "app/src/main/java/com/toolbox/allinone/media/onlinecinema/OnlineCinemaScreen.kt"
version_path = ROOT / "app/src/main/java/com/toolbox/allinone/core/AppVersion.kt"
preview_path = ROOT / "app/src/screenshotTest/kotlin/com/toolbox/allinone/ui/preview/CinemaShowcaseScreenshotTest.kt"
changelog_path = ROOT / "CHANGELOG_v2.6.md"
gradle_path = ROOT / "app/build.gradle.kts"

ui = ui_path.read_text(encoding="utf-8")
screen = screen_path.read_text(encoding="utf-8")
version = version_path.read_text(encoding="utf-8")
preview = preview_path.read_text(encoding="utf-8")
changelog = changelog_path.read_text(encoding="utf-8") if changelog_path.exists() else ""
gradle = gradle_path.read_text(encoding="utf-8")

checks = []
def check(name, ok):
    checks.append((name, bool(ok)))

# 组件与依赖
check("引入 Compose Foundation HorizontalPager / rememberPagerState", "import androidx.compose.foundation.pager.HorizontalPager" in ui and "import androidx.compose.foundation.pager.rememberPagerState" in ui)
check("引入动画核心 API（infiniteRepeatable/animateFloat/animateDpAsState/tween/RepeatMode）", all(x in ui for x in ["import androidx.compose.animation.core.RepeatMode", "import androidx.compose.animation.core.animateDpAsState", "import androidx.compose.animation.core.animateFloat", "import androidx.compose.animation.core.infiniteRepeatable", "import androidx.compose.animation.core.rememberInfiniteTransition", "import androidx.compose.animation.core.tween"]))
check("复用项目已声明的 compose-shimmer 1.5.0", 'implementation("com.valentinilk.shimmer:compose-shimmer:1.5.0")' in gradle and "import com.valentinilk.shimmer.rememberShimmer" in ui and "import com.valentinilk.shimmer.shimmer" in ui)
check("引入 graphicsLayer / LaunchedEffect / getValue / delay", all(x in ui for x in ["import androidx.compose.ui.graphics.graphicsLayer", "import androidx.compose.runtime.LaunchedEffect", "import androidx.compose.runtime.getValue", "import kotlinx.coroutines.delay"]))

# Hero 轮播
carousel = ui[ui.index("fun CinemaFeaturedCarousel("):ui.index("fun CinemaFilmCard(")]
check("新增 CinemaFeaturedCarousel 组件与完整回调", all(x in carousel for x in ["films: List<CinemaFilm>", "favoriteIds: Set<String>", "resolvingId: String?", "onPlay: (CinemaFilm) -> Unit", "onFavorite: (CinemaFilm) -> Unit", "onDetails: (CinemaFilm) -> Unit", "autoAdvance: Boolean = true"]))
check("轮播最多 5 部并区分页码状态", "val pages = films.take(5)" in carousel and "rememberPagerState(pageCount = { pages.size })" in carousel)
check("设备端使用 HorizontalPager 16:9 翻页", "HorizontalPager(" in carousel and "aspectRatio(16f / 9f)" in carousel and "pageSpacing = 8.dp" in carousel)
check("自动轮播 5.2 秒且受动效开关/预览保护", "delay(5200)" in carousel and "pagerState.animateScrollToPage((pagerState.currentPage + 1) % pages.size)" in carousel and "autoAdvance && motionEnabled && pages.size > 1 && !inspection" in carousel)
check("layoutlib 预览走静态分支避免 Pager 渲染不确定性", "val inspection = LocalInspectionMode.current" in carousel and "if (inspection) {" in carousel)
check("圆点指示器 18dp/6dp 动画宽度 + 1/N 页码", "if (selected) 18.dp else 6.dp" in carousel and "animateDpAsState(" in carousel and '"${pagerState.currentPage + 1}/${pages.size}"' in carousel)

# Ken Burns
hero = ui[ui.index("private fun cinemaHeroBackdropScale()"):ui.index("fun CinemaFeaturedCard(")]
check("Ken Burns 缓慢推近 1.02→1.10 / 9 秒往返", "initialValue = 1.02f" in hero and "targetValue = 1.10f" in hero and "tween(durationMillis = 9000)" in hero and "RepeatMode.Reverse" in hero)
check("Ken Burns 在预览/关闭动效时静止", "LocalInspectionMode.current || !LocalMotionEnabled.current" in hero)
featured = ui[ui.index("fun CinemaFeaturedCard("):ui.index("fun CinemaFeaturedCarousel(")]
check("Hero 底图应用 graphicsLayer 缩放", "backdropScale = cinemaHeroBackdropScale()" in featured and "scaleX = backdropScale" in featured and "scaleY = backdropScale" in featured)

# 呼吸灯
pulse = ui[ui.index("private fun CinemaOnAirPulse("):ui.index("fun CinemaLiveConsole(")]
check("新增 CinemaOnAirPulse 呼吸灯组件", "0.62f" in pulse and "1f" in pulse and "tween(durationMillis = 900)" in pulse and "RepeatMode.Reverse" in pulse)
check("呼吸灯在预览/关闭动效时静止", "LocalInspectionMode.current || !LocalMotionEnabled.current" in pulse)
console = ui[ui.index("fun CinemaLiveConsole("):ui.index("private fun CinemaConsoleAction(")]
check("直播中心标题接入呼吸灯替代静态圆点", "CinemaOnAirPulse()" in console and 'Box(Modifier.size(7.dp).clip(CircleShape).background(Color.White))' not in console)

# Shimmer 骨架与标题强调条
skel = ui[ui.index("fun CinemaSkeletonGrid("):ui.index("fun CinemaHeroSkeleton(")]
check("片库骨架使用共享 Shimmer + QfShimmerPlaceholder 扫光", "rememberShimmer(shimmerBounds = ShimmerBounds.Window)" in skel and skel.count("QfShimmerPlaceholder(") >= 3)
hero_skel = ui[ui.index("fun CinemaHeroSkeleton("):ui.index("private fun CinemaOnAirPulse(")]
check("Hero 骨架外框接入 shimmer 并遵守动效开关", "rememberShimmer(shimmerBounds = ShimmerBounds.Window)" in hero_skel and "if (motionEnabled) Modifier.shimmer(shimmer) else Modifier" in hero_skel)
section = ui[ui.index("fun CinemaSectionHeader("):ui.index("fun CinemaNoticeBar(")]
check("分区标题新增主题渐变强调条", "width(3.dp)" in section and "height(18.dp)" in section and "scheme.primary.copy(alpha = 0.42f)" in section)

# 页面接线
check("首页编辑推荐接入 Hero 轮播", "CinemaFeaturedCarousel(" in screen and "films = films.take(5)" in screen and "favoriteIds = favoriteFilms.map { it.identifier }.toSet()" in screen and "onPlay = { playFilm(it) }" in screen and "onFavorite = { toggleFavoriteFilm(it) }" in screen and "onDetails = { detailFilm = it }" in screen)
check("首页不再直接单卡渲染 CinemaFeaturedCard", "CinemaFeaturedCard(" not in screen)
check("保留 v45-v47 业务与相关推荐逻辑", all(x in screen for x in ["selectedChannelName", "fun selectChannel(channel: CinemaChannel)", "filmRequestId", "fun loadFilms(", "fun playFilm(", "fun importPlaylistText(", "fun loadEpg()", "fun scanHealth(", "ModalBottomSheet(", "relatedFilms = relatedFilms", "key(film.id) {", "films.chunked(2)"]) and "更多公版推荐" in ui)

# 预览
previews = re.findall(r'@Preview\(name = "([^"]+)"', preview)
check("仍为 6 张清风影厅截图", len(previews) == 6 and preview.count("@PreviewTest") == 6)
check("片库与暗色片库预览改用 Hero 轮播", preview.count("CinemaFeaturedCarousel(") == 2 and preview.count("films = sampleFilms.take(5)") == 2)
check("预览高度最终值：片库 1112 / 暗色 799 / 详情 940", 'name = "清风影厅片库", widthDp = 390, heightDp = 1112' in preview and 'name = "清风影厅暗色片库", widthDp = 390, heightDp = 799' in preview and 'name = "清风影厅影片详情", widthDp = 390, heightDp = 940' in preview)
check("详情相关推荐样例保留", "relatedFilms = sampleFilms.drop(1).take(6)" in preview)

# 公告/日志
ann = version[version.index("val ANNOUNCEMENTS = listOf("):]
check("新增 v48 动效与组件增强公告并排在 v47 前", 'id = "v2_6_cinema_motion_2026_12_19"' in ann and ann.index("v2_6_cinema_motion_2026_12_19") < ann.index("v2_6_cinema_ui_polish_2026_12_19"))
check("公告说明 Hero 轮播/Ken Burns/呼吸灯/Shimmer 与组件来源", all(x in version for x in ["Hero 轮播", "Ken Burns", "呼吸灯", "Compose Shimmer", "HorizontalPager", "compose-shimmer"]))
check("版本号冻结 2.6 / 26 且历史公告保留", 'const val NAME = "2.6"' in version and "const val CODE = 26" in version and "v2_6_cinema_ui_polish_2026_12_19" in version and "v2_6_cinema_video_feel_2026_12_19" in version and "v2_5_full_viewer_2026_12_14" in version)
check("CHANGELOG 追加第四十三节 Round v48", "## 四十三、" in changelog and "Round v48" in changelog and "Hero 轮播" in changelog and "Ken Burns" in changelog and "呼吸灯" in changelog and "Shimmer" in changelog)

for name, ok in checks:
    print(("PASS" if ok else "FAIL") + "  " + name)
print(f"RESULT: {sum(ok for _, ok in checks)}/{len(checks)} passed | previews={previews}")
if not all(ok for _, ok in checks):
    raise SystemExit(1)