from pathlib import Path
import hashlib
import re

ROOT = Path(__file__).resolve().parents[1]
base = ROOT / "app/src/main/java/com/toolbox/allinone"
player_kt = (base / "media/onlinecinema/OnlineCinemaPlayerScreen.kt").read_text(encoding="utf-8")
version_kt = (base / "core/AppVersion.kt").read_text(encoding="utf-8")
preview_kt = (ROOT / "app/src/screenshotTest/kotlin/com/toolbox/allinone/ui/preview/CinemaShowcaseScreenshotTest.kt").read_text(encoding="utf-8")
changelog = (ROOT / "CHANGELOG_v2.6.md").read_text(encoding="utf-8")

checks = []
def check(name, ok):
    checks.append((name, bool(ok)))

# 1. 片尾检测与倒计时
check("新增 5 秒自动连播常量与片尾状态", "private const val AUTO_NEXT_SECONDS = 5" in player_kt and "var endCardVisible by remember { mutableStateOf(false) }" in player_kt and "var endCountdown by remember { mutableIntStateOf(0) }" in player_kt)
check("ExoPlayer 播完进入 STATE_ENDED 时弹片尾卡", "if (playbackState == Player.STATE_ENDED) beginEndCard()" in player_kt)
check("hasNextEpisode 按当前线路最后一集判断", "fun hasNextEpisode(session: CinemaPlaybackSession? = activeSession): Boolean" in player_kt and "return current.episodeIndex < line.episodes.lastIndex" in player_kt)
check("beginEndCard 对直播/无会话不触发并设 5 秒或完结态", "fun beginEndCard() {\n        if (live) return\n        val current = activeSession ?: return\n        endCardVisible = true\n        endCountdown = if (hasNextEpisode(current)) AUTO_NEXT_SECONDS else 0\n    }" in player_kt)
check("倒计时 LaunchedEffect 每秒递减并在归零时播下一集", "LaunchedEffect(endCardVisible, endCountdown, activeSession?.activeLineIndex, activeSession?.episodeIndex)" in player_kt and "delay(1_000)" in player_kt and "endCountdown -= 1" in player_kt and "if (hasNextEpisode()) playNextEpisode() else endCountdown = 0" in player_kt)
check("playNextEpisode 走 applyEpisodeSelection 且切集不保留进度", "fun playNextEpisode() {" in player_kt and "applyEpisodeSelection(current.activeLineIndex, current.episodeIndex + 1, keepPosition = false)" in player_kt)
check("applyEpisodeSelection 成功后清空片尾卡与倒计时", "val nextSource = updated.sourceFor() ?: return\n        endCardVisible = false\n        endCountdown = 0" in player_kt)
check("重播本集 seekTo(0)+play 并收起片尾卡", "fun replayCurrentEpisode() {" in player_kt and "exoPlayer.seekTo(0L)" in player_kt and "exoPlayer.play()" in player_kt and 'seekHint = "重播本集"' in player_kt)
check("取消连播停止计时并提示", "fun cancelAutoNext() {" in player_kt and 'seekHint = "已取消自动连播"' in player_kt)
check("返回键与打开选集均先取消片尾计时", "endCardVisible -> {\n                endCardVisible = false\n                endCountdown = 0\n            }" in player_kt and "onClick = {\n                            endCardVisible = false\n                            endCountdown = 0\n                            episodeDrawerOpen = true\n                        }," in player_kt)
check("片尾卡仅在非直播且有会话时展示并接线全部动作", "if (endCardVisible && !live) {" in player_kt and "CinemaPlayerEndCard(" in player_kt and "onPlayNext = { playNextEpisode() }" in player_kt and "onReplay = { replayCurrentEpisode() }" in player_kt and "onCancelAuto = { cancelAutoNext() }" in player_kt and "onExit = { navController.popBackStack() }" in player_kt and "onOpenEpisodes = if (hasEpisodePicker)" in player_kt)

# 2. 片尾卡组件
card = player_kt[player_kt.index("internal fun CinemaPlayerEndCard("):]
check("新增 CinemaPlayerEndCard 组件与完整参数", "internal fun CinemaPlayerEndCard(" in card and "nextLabel: String?," in card and "countdownSeconds: Int," in card and "onOpenEpisodes: (() -> Unit)? = null," in card)
check("下一集态文案、倒计时环与三按钮", all(x in card for x in ['"片尾 · 即将自动播放"', '"下一集 · $nextLabel"', '"$seconds 秒后自动播放下一集"', '"立即播放下一集"', '"重播本集"', '"取消连播"']) and "CircularProgressIndicator(" in card and "progress = { seconds.coerceIn(0, AUTO_NEXT_SECONDS) / AUTO_NEXT_SECONDS.toFloat() }" in card)
check("完结态文案与重播/选集/返回", all(x in card for x in ['"片尾 · 全剧完结"', '"已播完最后一集"', '"当前线路共 $totalEpisodes 集已全部播完，可以重播本集或打开选集"', '"打开选集"', '"返回"', '"END"']))
check("片尾卡玻璃容器样式与背景防误触", "widthIn(max = 344.dp)" in card and "Color(0xF20E1728)" in card and "RoundedCornerShape(24.dp)" in card and "indication = null,\n                onClick = {}," in card)

# 3. 预览 / 图册
previews = re.findall(r'@Preview\(name = "([^"]+)"', preview_kt)
check("清风影厅预览扩为 11 张", len(previews) == 11 and preview_kt.count("@PreviewTest") == 11 and "清风影厅片尾提示" in previews and "清风影厅全剧完结" in previews)
check("新增两张 390×620 片尾预览并共用模拟舞台", 'name = "清风影厅片尾提示", widthDp = 390, heightDp = 620' in preview_kt and 'name = "清风影厅全剧完结", widthDp = 390, heightDp = 620' in preview_kt and "private fun CinemaPlayerStageBackdrop()" in preview_kt and "nextLabel = \"第4集\"" in preview_kt and "countdownSeconds = 5" in preview_kt and "nextLabel = null" in preview_kt and "totalEpisodes = 18" in preview_kt)
ref_dir = ROOT / "app/src/screenshotTestDebug/reference/com/toolbox/allinone/ui/preview/CinemaShowcaseScreenshotTestKt"
ref_files = sorted(ref_dir.glob("*.png"))
check("参考目录保留 11 张最新图且每种只有一份", len(ref_files) == 11 and len(list(ref_dir.glob("CinemaEndNext*.png"))) == 1 and len(list(ref_dir.glob("CinemaEndLast*.png"))) == 1 and len(list(ref_dir.glob("CinemaPlayerEpisodes*.png"))) == 1)
album = ROOT.parent / "界面设计图-v2.6"
idx_text = (album / "索引.txt").read_text(encoding="utf-8")
check("图册索引扩为 103 行", len(idx_text.splitlines()) == 103)
for pat, name, idx_name in [
    ("CinemaEndNextShowcaseScreenshot_*.png", "99-清风影厅-片尾提示.png", "99-清风影厅-片尾提示.png"),
    ("CinemaEndLastShowcaseScreenshot_*.png", "100-清风影厅-全剧完结.png", "100-清风影厅-全剧完结.png"),
    ("CinemaPlayerEpisodesShowcaseScreenshot_*.png", "98-清风影厅-播放器选集.png", "98-清风影厅-播放器选集.png"),
    ("CinemaLiveShowcaseScreenshot_*.png", "91-清风影厅-直播.png", "91-清风影厅-直播.png"),
]:
    refs = list(ref_dir.glob(pat))
    dst = album / name
    if len(refs) == 1 and dst.exists():
        data = dst.read_bytes(); h12 = hashlib.sha256(data).hexdigest()[:12]
        check(f"图册 {idx_name} 与最终渲染同版并登记哈希", data == refs[0].read_bytes() and f"{idx_name}\t{len(data)} bytes\t{h12}" in idx_text)
    else:
        check(f"图册 {idx_name} 与最终渲染同版并登记哈希", False)

# 4. 公告 / CHANGELOG
ann = version_kt[version_kt.index("val ANNOUNCEMENTS = listOf("):]
check("新增 v53 片尾自动下一集公告并置顶在 v52 前", 'id = "v2_6_cinema_auto_next_2026_12_20"' in ann and ann.index("v2_6_cinema_auto_next_2026_12_20") < ann.index("v2_6_cinema_player_episodes_2026_12_20"))
check("公告说明 5 秒倒计时/立即播放/取消连播/完结态", all(x in version_kt for x in ["片尾自动下一集", "5 秒倒计时圆环", "立即播放下一集", "取消连播", "全剧完结", "不会在后台误跳集", "版本号仍为 2.6 / versionCode 26"]))
check("版本号仍为 2.6 / 26 且历史公告保留", 'const val NAME = "2.6"' in version_kt and "const val CODE = 26" in version_kt and "v2_6_cinema_player_episodes_2026_12_20" in version_kt and "v2_6_cinema_episode_picker_2026_12_20" in version_kt)
check("CHANGELOG 追加第四十八节 Round v53", "## 四十八、" in changelog and "Round v53" in changelog and "片尾" in changelog and "自动下一集" in changelog)

for name, ok in checks:
    print(("PASS" if ok else "FAIL") + "  " + name)
print(f"RESULT: {sum(ok for _, ok in checks)}/{len(checks)} passed | previews={previews}")
if not all(ok for _, ok in checks):
    raise SystemExit(1)
