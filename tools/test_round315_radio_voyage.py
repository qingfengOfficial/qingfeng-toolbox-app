"""R85 静态契约与纯函数镜像测试（不运行 Gradle / 不启动模拟器）。

验证 Voyage 1.1.5 电台悬浮球文案、公开 Radio Browser 目录接入、
本机收藏/最近/自定义存储、页面内电台悬浮球与定时关闭接线，以及未新增权限/依赖。
"""
import json
import re
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
STATIONS = ROOT / "app/src/main/java/com/toolbox/allinone/media/RadioStations.kt"
FLOATING_BALL = ROOT / "app/src/main/java/com/toolbox/allinone/media/RadioFloatingBall.kt"
SCREEN = ROOT / "app/src/main/java/com/toolbox/allinone/media/RadioScreen.kt"
TOOLS = ROOT / "app/src/main/java/com/toolbox/allinone/ui/screens/ToolsScreen.kt"
ROUTES = ROOT / "app/src/main/java/com/toolbox/allinone/ui/QfRoutes.kt"
MAIN = ROOT / "app/src/main/java/com/toolbox/allinone/ui/MainScreen.kt"
APP_VERSION = ROOT / "app/src/main/java/com/toolbox/allinone/core/AppVersion.kt"
OPEN_SOURCE = ROOT / "app/src/main/java/com/toolbox/allinone/ui/screens/OpenSourceScreen.kt"
MANIFEST = ROOT / "app/src/main/AndroidManifest.xml"
APP_GRADLE = ROOT / "app/build.gradle.kts"

stations = STATIONS.read_text(encoding="utf-8")
ball = FLOATING_BALL.read_text(encoding="utf-8")
screen = SCREEN.read_text(encoding="utf-8")
tools = TOOLS.read_text(encoding="utf-8")
routes = ROUTES.read_text(encoding="utf-8")
main = MAIN.read_text(encoding="utf-8")
app_version = APP_VERSION.read_text(encoding="utf-8")
open_source = OPEN_SOURCE.read_text(encoding="utf-8")
manifest = MANIFEST.read_text(encoding="utf-8")
app_gradle = APP_GRADLE.read_text(encoding="utf-8")


def kotlin_string(name: str, source: str) -> str:
    match = re.search(rf'const val {name}\s*=\s*"([^"]+)"', source)
    assert match, f"missing Kotlin constant {name}"
    return match.group(1)


# --- 1. Voyage 1.1.5 电台悬浮球四条原文 ---
expected_strings = {
    "RADIO_FLOATING_BALL_CLOSE": "关闭悬浮球",
    "RADIO_FLOATING_BALL_COLLAPSE": "收回悬浮球",
    "RADIO_FLOATING_BALL_EXPAND": "展开播放控制",
    "RADIO_FLOATING_BALL_OPEN": "打开播放器",
}
for name, text in expected_strings.items():
    assert kotlin_string(name, ball) == text, (name, kotlin_string(name, ball))
    assert f'"{text}"' in ball

# 与官方 1.1.5 中文串对照（本机存在解包资源时额外核对；不存在时仅靠常量逐字断言）
voyage_zh = Path("/home/user/voyage-1.1.5-apktool/res/values-b+zh+Hans/strings.xml")
if voyage_zh.exists():
    voyage_text = voyage_zh.read_text(encoding="utf-8")
    for key, text in {
        "radio_floating_ball_close": "关闭悬浮球",
        "radio_floating_ball_collapse": "收回悬浮球",
        "radio_floating_ball_expand": "展开播放控制",
        "radio_floating_ball_open": "打开播放器",
    }.items():
        pattern = rf'<string name="{key}">([^<]*)</string>'
        match = re.search(pattern, voyage_text)
        assert match and match.group(1) == text, (key, match.group(1) if match else None)


# --- 2. RadioStations.kt：目录客户端 + 校验 + 本机存储 ---
stations_checks = {
    "uses public Radio Browser mirrors (not Voyage endpoint)": "de1.api.radio-browser.info" in stations
    and "nl1.api.radio-browser.info" in stations
    and "/json/stations/search" in stations
    and "hidebroken=true" in stations,
    "domestic search limits to CN": "countrycode=CN" in stations,
    "name search is URL encoded": 'URLEncoder.encode(keyword, "UTF-8")' in stations
    and 'append("&name=")' in stations,
    "falls back across hosts on failure": "for (host in apiHosts)" in stations
    and "connection.disconnect()" in stations,
    "parses resolved stream with original url fallback": 'optString("url_resolved").ifBlank { obj.optString("url") }' in stations,
    "maps station metadata": all(
        token in stations
        for token in ["stationuuid", "favicon", "country", "language", "tags", "codec", "bitrate", "homepage"]
    ),
    "rejects non-http stream urls": "fun isValidRadioStreamUrl(raw: String): Boolean" in stations
    and 'lower.startsWith("http://") || lower.startsWith("https://")' in stations
    and "url.any { it.isWhitespace() }" in stations,
    "dedupes by stream url and caps results": "stations.distinctBy { it.streamUrl }.take(60)" in stations,
    "store persists favorites/recents/custom separately": all(
        token in stations
        for token in ['KEY_FAVORITES = "favorites"', 'KEY_RECENTS = "recents"', 'KEY_CUSTOM = "custom"']
    ),
    "store caps favorites/recents/custom": "MAX_FAVORITES = 100" in stations
    and "MAX_RECENTS = 30" in stations
    and "MAX_CUSTOM = 50" in stations,
    "custom station validates name and stream": "if (name.isEmpty() || !isValidRadioStreamUrl(streamUrl)) return false" in stations,
    "decode tolerates corrupt json and invalid urls": "runCatching {" in stations
    and "getOrDefault(emptyList())" in stations
    and "if (!isValidRadioStreamUrl(streamUrl)) continue" in stations,
}
for name, passed in stations_checks.items():
    assert passed, name


# --- 3. RadioFloatingBall.kt：同一接口 + 拖拽 + 收/展/打开/关闭 ---
ball_checks = {
    "receives radio state and callbacks (no player creation)": "station: RadioStation" in ball
    and "isPlaying: Boolean" in ball
    and "isBuffering: Boolean" in ball
    and "expanded: Boolean" in ball
    and "onExpandedChange: (Boolean) -> Unit" in ball
    and "onToggle: () -> Unit" in ball
    and "onOpen: () -> Unit" in ball
    and "onClose: () -> Unit" in ball
    and "ExoPlayer" not in ball,
    "collapsed ball uses expand semantics and click": 'contentDescription = RADIO_FLOATING_BALL_EXPAND' in ball
    and "onClickLabel = RADIO_FLOATING_BALL_EXPAND" in ball
    and "{ onExpandedChange(true) }" in ball,
    "collapsed ball drags with shared bounded helper": "detectDragGestures" in ball
    and "change.consume()" in ball
    and "clampFloatingBallDrag(" in ball,
    "collapsed drag bounds reserve 82dp / 230dp / 96dp": "screenWidthDp.dp - 82.dp" in ball
    and "screenHeightDp.dp - 230.dp" in ball
    and "96.dp.toPx()" in ball,
    "expanded panel collapses with collapse label": 'contentDescription = RADIO_FLOATING_BALL_COLLAPSE' in ball
    and "{ onExpandedChange(false) }" in ball,
    "expanded panel opens player and closes": 'contentDescription = RADIO_FLOATING_BALL_OPEN' in ball
    and 'contentDescription = RADIO_FLOATING_BALL_CLOSE' in ball
    and "onOpen" in ball
    and "onClose" in ball,
    "toggle button uses play/pause state": "if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow" in ball,
    "position is saveable and respects reduced motion": "rememberSaveable { mutableFloatStateOf(0f) }" in ball
    and "LocalMotionEnabled.current" in ball,
}
for name, passed in ball_checks.items():
    assert passed, name


# --- 4. RadioScreen.kt：播放器复用 + 目录 + 列表 + 定时关闭 + 悬浮球接线 ---
screen_checks = {
    "creates exactly one page-scoped ExoPlayer and releases it": screen.count("ExoPlayer.Builder(context).build()") == 1
    and "DisposableEffect(player)" in screen
    and "player.release()" in screen,
    "player listener tracks playing/buffering/error": "override fun onIsPlayingChanged" in screen
    and "override fun onPlaybackStateChanged" in screen
    and "override fun onPlayerError(error: PlaybackException)" in screen
    and "player.addListener(listener)" in screen
    and "player.removeListener(listener)" in screen,
    "playStation sets media item and starts stream": "player.setMediaItem(MediaItem.fromUri(station.streamUrl))" in screen
    and "player.prepare()" in screen
    and "player.playWhenReady = true" in screen
    and "store.recordRecent(station)" in screen,
    "supports five tabs (domestic/international/favorites/recents/custom)": all(
        token in screen for token in ['DOMESTIC("国内")', 'INTERNATIONAL("国际")', 'FAVORITES("收藏")', 'RECENTS("最近")', 'CUSTOM("自定义")']
    ),
    "loads catalog via LaunchedEffect and retry token": "LaunchedEffect(tab, submittedQuery, refreshToken)" in screen
    and "RadioCatalog.search(" in screen
    and "scope = if (tab == RadioTab.DOMESTIC) RadioScope.DOMESTIC else RadioScope.INTERNATIONAL" in screen,
    "handles empty state, error state and retry": 'Text("重试")' in screen
    and "还没有收藏的电台" in screen
    and "还没有收听记录" in screen
    and "还没有自定义电台" in screen,
    "custom station dialog validates and saves": "saveCustomFromForm()" in screen
    and "!isValidRadioStreamUrl(url)" in screen
    and "store.saveCustom(" in screen
    and "添加自定义电台" in screen,
    "delete custom station asks for confirmation": "pendingDelete" in screen
    and "store.deleteCustom(station.id)" in screen
    and "删除自定义电台" in screen,
    "favorite toggle persists and updates list": "store.toggleFavorite(station)" in screen
    and "favorites = store.favorites()" in screen,
    "mini player exposes collapse-to-ball entry": 'contentDescription = RADIO_FLOATING_BALL_COLLAPSE' in screen
    and "radioFloatingExpanded = false\n                        radioFloatingBall = true" in screen,
    "floating ball is mounted in page overlay": "RadioFloatingBall(" in screen
    and "station = miniStation" in screen
    and "expanded = radioFloatingExpanded" in screen
    and "onExpandedChange = { radioFloatingExpanded = it }" in screen,
    "ball open restores mini player and close clears state": "radioFloatingBall = false\n                        radioFloatingExpanded = false" in screen
    and "onClose = { closePlayer() }" in screen,
    "close player stops and resets all playback/timer/ball state": "fun closePlayer()" in screen
    and "player.stop()" in screen
    and "currentStation = null" in screen,
    "back handler peels panel -> ball -> route": "radioFloatingBall && radioFloatingExpanded -> radioFloatingExpanded = false" in screen
    and "radioFloatingBall -> radioFloatingBall = false" in screen
    and "else -> navController.popBackStack()" in screen,
    "sleep timer supports 15/30/60 minutes and pauses at zero": "0 -> 15" in screen
    and "15 -> 30" in screen
    and "30 -> 60" in screen
    and "player.pause()" in screen
    and "定时关闭已到，已暂停播放" in screen,
    "no system overlay permission or foreground service usage": "SYSTEM_ALERT_WINDOW" not in screen
    and "ForegroundService" not in screen
    and "SYSTEM_ALERT_WINDOW" not in ball,
}
for name, passed in screen_checks.items():
    assert passed, name


# --- 5. 接线：路由、工具中心、MainScreen、版本与公告顺序 ---
wire_checks = {
    "route constant added": 'const val TOOL_RADIO = "tool_radio"' in routes,
    "tool center item is visible and describes radio": 'ToolItem("在线电台", Icons.Default.Radio, QfRoutes.TOOL_RADIO' in tools
    and '"媒体", "Voyage", false' in tools
    and "Radio Browser" in tools and "悬浮球" in tools,
    "tool count increased from 124 to 125": len(
        re.findall(r"\bToolItem\(", tools[tools.index("val toolItems = listOf("):tools.index("data class ToolBundle")])
    ) == 125,
    "nav route registered to RadioScreen": "composable(QfRoutes.TOOL_RADIO) { RadioScreen(navController) }" in main
    and "import com.toolbox.allinone.media.RadioScreen" in main,
    "tool route is automatically full-screen via tool_ prefix": 'route.startsWith("tool_")' in main,
    "version stays 2.6 / 26": 'versionName = "2.6"' in app_gradle
    and "versionCode = 26" in app_gradle
    and 'const val NAME = "2.6"' in app_version
    and "const val CODE = 26" in app_version,
    "R85 announcement exists and is newest": "v2_6_radio_voyage_r85_2026_12_24" in app_version
    and app_version.index("v2_6_radio_voyage_r85_2026_12_24")
    < app_version.index("v2_6_video_floating_window_r84_2026_12_24"),
    "R85 announcement mentions radio + limits": all(
        token in app_version
        for token in ["电台", "Radio Browser", "124 → 125", "不申请系统悬浮窗", "music_daily_plugin_off"]
    ),
    "open source group is newest and cites Radio Browser": open_source.index("R85 Voyage 1.1.5 电台 + 电台悬浮球")
    < open_source.index("R84 Voyage 1.1.5 视频小窗")
    and "https://www.radio-browser.info/" in open_source,
    "no system overlay permission or media projection added": "SYSTEM_ALERT_WINDOW" not in manifest
    and "FOREGROUND_SERVICE_MEDIA_PROJECTION" not in manifest,
    "radio does not declare a service": "RadioService" not in manifest
    and "RadioService" not in screen,
    "no new dependency for radio catalog": "radio-browser" not in app_gradle
    and "implementation(\"androidx.media3:media3-exoplayer:1.5.1\")" in app_gradle,
    "INTERNET permission already exists for streaming": 'android.permission.INTERNET' in manifest,
}
for name, passed in wire_checks.items():
    assert passed, name


# --- 6. Python 镜像：Radio Browser JSON 解析 + URL 校验 + 悬浮球边界夹紧 ---
def valid_url(raw: str) -> bool:
    url = raw.strip()
    if not url or any(ch.isspace() for ch in url):
        return False
    lower = url.lower()
    return len(url) > 8 and (lower.startswith("http://") or lower.startswith("https://"))


def parse_stations(raw_json: str):
    data = json.loads(raw_json)
    result = []
    for item in data:
        stream = (item.get("url_resolved") or item.get("url") or "").strip()
        if not valid_url(stream):
            continue
        name = (item.get("name") or "").strip() or "未命名电台"
        uuid = (item.get("stationuuid") or "").strip() or stream
        result.append({
            "id": uuid,
            "name": name,
            "streamUrl": stream,
            "bitrate": max(0, int(item.get("bitrate") or 0)),
        })
    seen = set()
    deduped = []
    for station in result:
        if station["streamUrl"] in seen:
            continue
        seen.add(station["streamUrl"])
        deduped.append(station)
    return deduped[:60]


def clamp_ball(cur_x, cur_y, dx, dy, max_left, max_up, max_down):
    left = max(0.0, max_left)
    up = max(0.0, max_up)
    down = max(0.0, max_down)
    x = min(0.0, max(-left, cur_x + dx))
    y = min(down, max(-up, cur_y + dy))
    return x, y


def approx(pair, expected, eps=1e-4):
    return abs(pair[0] - expected[0]) < eps and abs(pair[1] - expected[1]) < eps


assert valid_url("https://piccpndali.v.myalicdn.com/audio/cctv13_2.m3u8")
assert valid_url("http://stream.example.com/radio.mp3")
assert not valid_url("javascript:alert(1)")
assert not valid_url("ftp://example.com/radio")
assert not valid_url("")
assert not valid_url("https://example.com/a b.mp3")
assert not valid_url("https://")

sample = json.dumps([
    {"stationuuid": "u1", "name": "CNR-1 中国之声", "url_resolved": "https://a.example/1.mp3", "bitrate": 64},
    {"stationuuid": "u2", "name": "", "url_resolved": "", "url": "http://b.example/2", "bitrate": -3},
    {"stationuuid": "u3", "name": "bad", "url_resolved": "javascript:alert(1)"},
    {"stationuuid": "u4", "name": "duplicate", "url_resolved": "https://a.example/1.mp3"},
    {"stationuuid": "", "name": "CNR-3 音乐之声", "url": "https://c.example/3.m3u8", "bitrate": 128},
])
parsed = parse_stations(sample)
assert len(parsed) == 3, parsed
assert parsed[0]["id"] == "u1" and parsed[0]["bitrate"] == 64
assert parsed[1]["name"] == "未命名电台" and parsed[1]["bitrate"] == 0
assert parsed[2]["id"] == "https://c.example/3.m3u8"
assert [p["streamUrl"] for p in parsed] == [
    "https://a.example/1.mp3", "http://b.example/2", "https://c.example/3.m3u8"
]

assert approx((360 - 82, 800 - 230), (278.0, 570.0))
assert approx((320 - 82, 640 - 230), (238.0, 410.0))
assert approx((max(0, 200 - 82), max(0, 180 - 230)), (118.0, 0.0))
assert approx(clamp_ball(0.0, 0.0, -500.0, -999.0, 278.0, 570.0, 96.0), (-278.0, -570.0))
assert approx(clamp_ball(0.0, 0.0, 100.0, 100.0, 278.0, 570.0, 96.0), (0.0, 96.0))
assert approx(clamp_ball(-200.0, -500.0, -100.0, -100.0, 278.0, 570.0, 96.0), (-278.0, -570.0))
assert approx(clamp_ball(-200.0, -500.0, 250.0, 800.0, 278.0, 570.0, 96.0), (0.0, 96.0))
assert approx(clamp_ball(0.0, 0.0, -10.0, -10.0, -5.0, -5.0, 96.0), (0.0, 0.0))

print("R85 radio + floating ball: all static contracts and mirrored pure-function checks passed")