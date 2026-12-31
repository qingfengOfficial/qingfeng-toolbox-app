#!/usr/bin/env python3
"""R98 静态核对：Voyage 1.1.5 music_status_*（25 条）状态栏歌词。"""
from __future__ import annotations

import re
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
JAVA = ROOT / "app/src/main/java/com/toolbox/allinone"
BYTECODE = Path("/home/user/voyage-1.1.5-apktool/res/values-b+zh+Hans/strings.xml")
MODEL = JAVA / "media/MusicStatus.kt"
STORE = JAVA / "media/MusicStatusStore.kt"
CTRL = JAVA / "media/MusicStatusController.kt"
SHEET = JAVA / "media/MusicStatusSheet.kt"
REPO = JAVA / "data/media/MediaPlaybackRepository.kt"
PLAYER = JAVA / "media/MediaPlayerScreen.kt"
MINE = JAVA / "media/MusicMineScreen.kt"
APP_VERSION = JAVA / "core/AppVersion.kt"
OPEN_SOURCE = JAVA / "ui/screens/OpenSourceScreen.kt"
README = ROOT / "README.md"
MANIFEST = ROOT / "app/src/main/AndroidManifest.xml"
GRADLE = ROOT / "app/build.gradle.kts"
TOOLS = JAVA / "ui/screens/ToolsScreen.kt"
BRAND_WORDS = ["Voyage", "彩云", "Open-Meteo", "国家预警", "MeloX", "Moodist"]


def read(p: Path) -> str:
    return p.read_text(encoding="utf-8")


def strip_kotlin_strings_and_comments(src: str) -> str:
    out: list[str] = []
    i, n = 0, len(src)
    while i < n:
        ch = src[i]
        nxt = src[i + 1] if i + 1 < n else ""
        if ch == "/" and nxt == "/":
            i += 2
            while i < n and src[i] != "\n":
                i += 1
            continue
        if ch == "/" and nxt == "*":
            i += 2
            while i + 1 < n and not (src[i] == "*" and src[i + 1] == "/"):
                i += 1
            i += 2
            continue
        if ch in "\"'":
            quote = ch
            i += 1
            while i < n:
                if src[i] == "\\":
                    i += 2
                    continue
                if src[i] == quote:
                    i += 1
                    break
                i += 1
            out.append('""' if quote == '"' else "''")
            continue
        out.append(ch)
        i += 1
    return "".join(out)


def brackets_balanced(src: str) -> bool:
    cleaned = strip_kotlin_strings_and_comments(src)
    pairs = {")": "(", "]": "[", "}": "{"}
    stack: list[str] = []
    for ch in cleaned:
        if ch in "([{":
            stack.append(ch)
        elif ch in pairs:
            if not stack or stack[-1] != pairs[ch]:
                return False
            stack.pop()
    return not stack


def count_tool_items(src: str) -> int:
    return src[src.index("val toolItems = listOf("):src.index("data class ToolBundle")].count("ToolItem(")


def voyage_strings() -> dict[str, str]:
    text = read(BYTECODE)
    result = {}
    for m in re.finditer(r'<string name="([^"]+)">(.*?)</string>', text):
        result[m.group(1)] = m.group(2).replace("\\'", "'").replace("\\\"", '"').replace("&amp;", "&")
    return result


def check(cond: bool, msg: str) -> None:
    if not cond:
        raise AssertionError(msg)


VOYAGE = voyage_strings()
STATIC_MAP = {
    "ERROR": "music_status_error",
    "LX_OFF": "music_status_lx_off",
    "LYRICS": "music_status_lyrics",
    "LYRICS_ALBUM": "music_status_lyrics_album",
    "LYRICS_CASTING": "music_status_lyrics_casting",
    "LYRICS_CREDITS": "music_status_lyrics_credits",
    "LYRICS_ENABLE": "music_status_lyrics_enable",
    "LYRICS_FOLLOW_OFFSET": "music_status_lyrics_follow_offset",
    "LYRICS_KARAOKE": "music_status_lyrics_karaoke",
    "LYRICS_MISSING": "music_status_lyrics_missing",
    "LYRICS_OFFSET": "music_status_lyrics_offset",
    "LYRICS_OUTDATED": "music_status_lyrics_outdated",
    "LYRICS_RECHECK": "music_status_lyrics_recheck",
    "LYRICS_RESET_CONFIRM": "music_status_lyrics_reset_confirm",
    "LYRICS_SECTION_CONTENT": "music_status_lyrics_section_content",
    "LYRICS_SERVICE": "music_status_lyrics_service",
    "LYRICS_SHOWING": "music_status_lyrics_showing",
    "LYRICS_TITLE_FALLBACK": "music_status_lyrics_title_fallback",
    "LYRICS_UNSUPPORTED": "music_status_lyrics_unsupported",
    "NETWORK": "music_status_network",
    "NO_SOURCE": "music_status_no_source",
    "PLUGIN": "music_status_plugin",
    "YOUTUBE_REFUSED": "music_status_youtube_refused",
    "YOUTUBE_UNREACHABLE": "music_status_youtube_unreachable",
}
TEMPLATE = ("LYRICS_CONNECTED", "music_status_lyrics_connected")
status_keys = {k for k in VOYAGE if k.startswith("music_status_")}
check(len(status_keys) == 25, f"Voyage should have 25 music_status_* strings, got {len(status_keys)}")
check(set(STATIC_MAP.values()) | {TEMPLATE[1]} == status_keys, "map + template must cover all 25 keys")

model_src = read(MODEL)
store_src = read(STORE)
ctrl_src = read(CTRL)
sheet_src = read(SHEET)
check("android." not in model_src, "MusicStatus.kt must stay pure Kotlin/JVM")
for key, vk in STATIC_MAP.items():
    expected = VOYAGE[vk]
    check(f'const val {key} = "{expected}"' in model_src,
          f"MusicStatusText.{key} must equal {vk}: {expected}")
expected_connected = VOYAGE[TEMPLATE[1]].replace("$", "\\$")
check(f'const val {TEMPLATE[0]} = "{expected_connected}"' in model_src,
      f"LYRICS_CONNECTED template must equal {VOYAGE[TEMPLATE[1]]}")
for own in ['RESET = "恢复默认"', 'CLOSE = "关闭"', 'CONFIRM = "确认"', 'CANCEL = "取消"',
            'CHANNEL_NAME = "状态栏歌词"', 'DP_SUFFIX = "dp"']:
    check(own in model_src, f"own string missing: {own}")
for path in [MODEL, STORE, CTRL, SHEET]:
    src = read(path)
    for word in BRAND_WORDS:
        check(word not in src, f"{path.name} contains reference brand word: {word}")

# 规则静态契约 + 镜像
for token in [
    "enum class MusicStatusErrorKind", "data class MusicStatusSettings(",
    "val enabled: Boolean = false", "val includeAlbum: Boolean = false",
    "val showWhenCasting: Boolean = false", "val hideCredits: Boolean = false",
    "val followOffset: Boolean = true", "val karaoke: Boolean = false",
    "val offsetDp: Int = 0", "val titleFallback: Boolean = true",
    "const val MIN_OFFSET_DP = -40", "const val MAX_OFFSET_DP = 40", "const val STEP_DP = 4",
    "fun sanitize(settings: MusicStatusSettings)",
    "fun errorText(kind: MusicStatusErrorKind)",
    "fun connectedText(version: Int)",
    "fun isCreditLine(text: String)",
    "fun displayLineIndex(", "LyricParser.activeIndex(lines, positionMs)",
    "fun displayLineText(line: LyricLine, positionMs: Long, karaoke: Boolean)",
    "word.startMs <= positionMs", "fun statusBarText(",
    "settings.enabled", "settings.showWhenCasting", "safePosition - offsetMs",
    "settings.hideCredits", "settings.titleFallback",
    "fun notificationTitle(", "settings.includeAlbum",
    "fun offsetLabel(offsetDp: Int)",
    "MusicStatusErrorKind.NETWORK -> MusicStatusText.NETWORK",
    "MusicStatusErrorKind.YOUTUBE_UNREACHABLE -> MusicStatusText.YOUTUBE_UNREACHABLE",
]:
    check(token in model_src, f"MusicStatus.kt missing: {token}")


def credit(line):
    words = ["作词", "作曲", "编曲", "制作", "出品", "监制", "混音", "母带", "和声", "录音",
             "lyricist", "composer", "producer", "arranger", "mixing", "mastering", "op:", "sp:"]
    return any(w in line.lower() for w in words)


def active_index(times, pos):
    idx = -1
    for i, t in enumerate(times):
        if t <= pos:
            idx = i
        else:
            break
    return idx


def display_index(texts, times, pos, hide_credits):
    if not texts:
        return -1
    idx = active_index(times, pos)
    if not hide_credits:
        return idx
    if idx >= 0 and texts[idx].strip() and not credit(texts[idx]):
        return idx
    for i in range(idx - 1, -1, -1):
        if texts[i].strip() and not credit(texts[i]):
            return i
    return -1


texts = ["作词 : 某人", "第一句歌词", "作曲 : 另一人", "第二句歌词"]
times = [0, 1000, 3000, 4000]
assert display_index(texts, times, 1500, False) == 1
assert display_index(texts, times, 1500, True) == 1
assert display_index(texts, times, 3500, True) == 1   # credit line skipped -> previous lyric
assert display_index(["纯音乐", "作词 : 某人"], [0, 1000], 1500, True) == 0
assert display_index([], [], 0, True) == -1
assert credit("Composer: Someone") and credit("OP: Label") and not credit("第一句歌词")
# 逐字前缀镜像
words = [(0, "你"), (200, "好"), (400, "吗")]
pos = 350
assert "".join(w for t, w in words if t <= pos) == "你好"
assert "".join(w for t, w in words if t <= 0) == "你"
# 偏移：offsetMs=500，position=1500 -> lookup=1000
assert max(0, 1500 - 500) == 1000

# 存储
for token in [
    "object MusicStatusStore", 'private const val PREFS = "qf_music_status"',
    'private const val KEY_ENABLED = "enabled"', 'private const val KEY_ALBUM = "include_album"',
    'private const val KEY_CASTING = "show_when_casting"', 'private const val KEY_CREDITS = "hide_credits"',
    'private const val KEY_FOLLOW_OFFSET = "follow_offset"', 'private const val KEY_KARAOKE = "karaoke"',
    'private const val KEY_OFFSET_DP = "offset_dp"', 'private const val KEY_TITLE_FALLBACK = "title_fallback"',
    "val DEFAULTS = MusicStatusSettings()", "fun load(context: Context): MusicStatusSettings",
    "fun save(context: Context, settings: MusicStatusSettings): MusicStatusSettings",
    "fun reset(context: Context): MusicStatusSettings = save(context, DEFAULTS)",
    "MusicStatusRules.sanitize(",
]:
    check(token in store_src, f"MusicStatusStore.kt missing: {token}")

# 控制器 / 运行时 / 通知 / 探测
for token in [
    "enum class SuperLyricProbeStatus", "data class SuperLyricProbe(",
    "object MusicStatusController", "fun probeSuperLyric(context: Context? = null): SuperLyricProbe",
    "Build.VERSION_CODES.O", 'const val SERVICE_V4 = "super_lyric.v4"',
    'const val SERVICE_LEGACY = "super_lyric"', 'const val SUPER_LYRIC_PACKAGE = "com.hchen.superlyric"',
    'Class.forName("android.os.ServiceManager")', 'getMethod("getService", String::class.java)',
    "SuperLyricProbeStatus.CONNECTED, apiVersion = 4", "SuperLyricProbeStatus.OUTDATED",
    "SuperLyricProbeStatus.MISSING", "SuperLyricProbeStatus.UNSUPPORTED",
    "fun probeStatusText(probe: SuperLyricProbe)",
    "MusicStatusRules.connectedText(probe.apiVersion)",
    "fun applySettings(context: Context, settings: MusicStatusSettings)",
    "MusicStatusStore.save(appContext, settings)", "AppContainer.from(appContext).media.state.value",
    "MusicStatusNotifier.update(", "MusicStatusLyricRuntime.loadForTrack(",
    "fun resetSettings(context: Context)",
    "object MusicStatusLyricRuntime", "fun updateLyrics(uri: String, lines: List<LyricLine>)",
    "fun linesFor(uri: String)", "fun hasLines(uri: String)",
    "suspend fun loadForTrack(context: Context, uri: String, title: String, artist: String)",
    "MusicApiClient.songIdForUrl(", "MusicLyricsCache.get(songId)", "MusicApiClient.lyricDetailedAny(songId)",
    "MusicLyricsCache.put(songId, it)", "LyricParser.parseMerged(",
    "yrc = payload.yrc", "lrc = payload.lrc", "translatedLrc = payload.translation",
    "romanizedLrc = payload.roman",
    "object MusicStatusNotifier", 'const val CHANNEL_ID = "music_status_lyric"',
    "const val NOTIFICATION_ID = 1002", "fun ensureChannel(context: Context)",
    "NotificationChannel(CHANNEL_ID, MusicStatusText.CHANNEL_NAME, NotificationManager.IMPORTANCE_LOW)",
    "fun update(", "uri: String,", "title: String,", "artist: String,", "album: String,", "playing: Boolean,", "positionMs: Long,",
    "MusicStatusStore.load(appContext)", "if (!settings.enabled)",
    "LyricsOffsetStore.load(appContext).effectiveOffset(lyricsTrackKey(uri, title, artist))",
    "if (settings.followOffset)", "isCasting = false", "MusicStatusRules.statusBarText(",
    "MusicStatusRules.notificationTitle(settings, title, album)",
    "if (signature == lastSignature) return", "R.drawable.ic_notify_music",
    "NotificationCompat.Builder(appContext, CHANNEL_ID)", "setOngoing(true)",
    "setSilent(true)", "setOnlyAlertOnce(true)", "NOTIFICATION_ID, builder.build()",
    "MusicStatusLyricRuntime.isShowing = true", "fun cancel(context: Context)",
    "MusicStatusLyricRuntime.isShowing = false",
]:
    check(token in ctrl_src, f"MusicStatusController.kt missing: {token}")
check("import com.hchen" not in ctrl_src and "ISuperLyricService" not in ctrl_src,
      "must not import/bind SuperLyric AIDL")
check("getService" in ctrl_src and "super_lyric.v4" in ctrl_src,
      "SuperLyric probe must be reflection-only service lookup")
check("super_lyric.v4\").register" not in ctrl_src and "publish(" not in ctrl_src,
      "must not register or publish to SuperLyric")

# 面板与接线
for token in [
    "fun MusicStatusSheet(onDismiss: () -> Unit)", "MusicStatusStore.load(context)",
    "MusicStatusController.probeSuperLyric(context)", "MusicStatusLyricRuntime.isShowing",
    "MusicStatusController.probeStatusText(probe)", "MusicStatusText.LYRICS_SERVICE",
    "MusicStatusText.LYRICS_RECHECK", "MusicStatusText.LYRICS_SHOWING",
    "MusicStatusText.LYRICS_SECTION_CONTENT", "MusicStatusText.LYRICS_ENABLE",
    "MusicStatusText.LYRICS_ALBUM", "MusicStatusText.LYRICS_CASTING",
    "MusicStatusText.LYRICS_CREDITS", "MusicStatusText.LYRICS_KARAOKE",
    "MusicStatusText.LYRICS_FOLLOW_OFFSET", "MusicStatusText.LYRICS_TITLE_FALLBACK",
    "MusicStatusText.LYRICS_OFFSET", "MusicStatusRules.offsetLabel(settings.offsetDp)",
    "MusicStatusRules.STEP_DP", "MusicStatusRules.MIN_OFFSET_DP", "MusicStatusRules.MAX_OFFSET_DP",
    "MusicStatusText.RESET", "MusicStatusText.LYRICS_RESET_CONFIRM",
    "MusicStatusController.resetSettings(context)", "MusicStatusText.CONFIRM",
    "MusicStatusText.CANCEL", "MusicStatusText.CLOSE", "AlertDialog(",
    "QfSwitch(", "ModalBottomSheet(", "QfPopupDefaults.sheetShape", "QfSwitch",
]:
    check(token in sheet_src, f"MusicStatusSheet.kt missing: {token}")

repo_src = read(REPO)
for token in [
    "import com.toolbox.allinone.media.MusicStatusLyricRuntime",
    "import com.toolbox.allinone.media.MusicStatusNotifier",
    "private var lastStatusLyricUri: String? = null",
    "if (statusUri != lastStatusLyricUri)",
    "MusicStatusLyricRuntime.loadForTrack(appContext, statusUri, current.title, current.artist)",
    "MusicStatusNotifier.update(", "album = current.album", "positionMs = positionMs",
]:
    check(token in repo_src, f"MediaPlaybackRepository missing: {token}")

player_src = read(PLAYER)
for token in [
    "MusicStatusLyricRuntime.updateLyrics(audioUri.toString(), lyrics)",
    "LaunchedEffect(lyrics, audioUri, state.title, state.artist)",
]:
    check(token in player_src, f"MediaPlayerScreen missing: {token}")

mine_src = read(MINE)
for token in [
    "var showStatusLyrics by remember { mutableStateOf(false) }",
    "MusicStatusText.LYRICS", "showStatusLyrics = true",
    "if (showStatusLyrics)", "MusicStatusSheet(onDismiss = { showStatusLyrics = false })",
]:
    check(token in mine_src, f"MusicMineScreen missing: {token}")

manifest_src = read(MANIFEST)
for perm in ["BIND_NOTIFICATION_LISTENER_SERVICE", "SYSTEM_ALERT_WINDOW",
             "REQUEST_IGNORE_BATTERY_OPTIMIZATIONS", "FOREGROUND_SERVICE_SPECIAL_USE"]:
    check(perm not in manifest_src, f"R98 must not add permission: {perm}")
check("MusicStatus" not in manifest_src, "R98 must not add manifest service/receiver")

# 公告 / 开源 / README / 版本
app_version = read(APP_VERSION)
check("ANNOUNCEMENT_BODY_2026_12_25_R98" in app_version, "R98 body missing")
check("v2_6_music_status_lyrics_r98_2026_12_25" in app_version, "R98 announcement id missing")
check(app_version.find('id = "v2_6_music_status_lyrics_r98_2026_12_25"') <
      app_version.find('id = "v2_6_music_background_r97_2026_12_25"'), "R98 must be above R97")
ann = app_version[app_version.index("ANNOUNCEMENT_BODY_2026_12_25_R98"):
                   app_version.index("ANNOUNCEMENT_BODY_2026_12_25_R97")]
for needle in ["状态栏歌词", "music_status_*", "25 条", "MusicStatus.kt", "MusicStatusStore.kt",
               "MusicStatusController.kt", "MusicStatusSheet.kt", "125 项",
               "2.6 / versionCode 26", "未运行 Gradle", "SuperLyric", "状态栏偏移"]:
    check(needle in ann, f"R98 announcement missing: {needle}")

open_source = read(OPEN_SOURCE)
r98_group = "R98 Voyage 1.1.5 状态栏歌词（常驻通知歌词 / 逐字与制作信息过滤 / SuperLyric 探测）"
r97_group = "R97 Voyage 1.1.5 后台播放（播放通知 / 忽略电池优化 / 省电策略 / 自启动检查）"
check(r98_group in open_source and r97_group in open_source, "OpenSource R98/R97 groups missing")
check(open_source.find(r98_group) < open_source.find(r97_group), "OpenSource R98 must be above R97")
r98_section = open_source[open_source.index(r98_group):open_source.index(r97_group)]
for needle in ["music_status_*", "25 条", "MusicStatus.kt", "MusicStatusStore.kt",
               "MusicStatusController.kt", "MusicStatusSheet.kt", "music_status_lyric",
               "SuperLyric", "未新增依赖/权限/Service/资产", "未接入参考在线接口"]:
    check(needle in r98_section, f"OpenSource R98 missing: {needle}")

readme = read(README)
check(re.search(r"当前版本（v2\.6 / versionCode 26，R(?:9\d|1\d{2,}) 持续增强）", readme) is not None,
      "README version header must be R98+")
check(readme.find("R98 增强（Voyage 1.1.5 状态栏歌词 / 常驻通知歌词与 SuperLyric 探测）") <
      readme.find("R97 增强（Voyage 1.1.5 后台播放 / 通知、电池优化与自启动状态检查）"),
      "README R98 must be above R97")
for needle in ["CHANGELOG_v2.6_R98.md", "ROUND328_R98_VOYAGE_MUSIC_STATUS_20261225.md",
               "MusicStatus.kt", "MusicStatusStore.kt", "MusicStatusController.kt",
               "MusicStatusSheet.kt", "125 项", "未编译", "SuperLyric"]:
    check(needle in readme, f"README R98 missing: {needle}")

check(count_tool_items(read(TOOLS)) == 125, "tool count must remain 125")
gradle = read(GRADLE)
check("versionCode = 26" in gradle and 'versionName = "2.6"' in gradle, "version must stay 2.6/26")
check("SuperLyric" not in gradle and "MediaStatus" not in gradle and "MusicStatus" not in gradle,
      "R98 must not add gradle dependency/config")

for name in ["CHANGELOG_v2.6_R98.md", "reports/ROUND328_R98_VOYAGE_MUSIC_STATUS_20261225.md"]:
    check((ROOT / name).exists(), f"missing R98 doc: {name}")
check(Path("/home/user/.doubao/agent_mode/workspace/experience/qingfeng-toolbox-r98-music-status.md").exists(),
      "missing R98 experience file")
changelog = read(ROOT / "CHANGELOG_v2.6_R98.md")
for needle in ["R98", "music_status_*", "MusicStatus.kt", "MusicStatusStore.kt",
               "MusicStatusController.kt", "MusicStatusSheet.kt", "MediaPlaybackRepository",
               "MediaPlayerScreen", "未运行 Gradle", "25 条", "125 项", "SuperLyric", "状态栏偏移"]:
    check(needle in changelog, f"CHANGELOG R98 missing: {needle}")
report = read(ROOT / "reports/ROUND328_R98_VOYAGE_MUSIC_STATUS_20261225.md")
for needle in ["ROUND328", "R98", "music_status_*", "25 条", "未运行 Gradle",
               "MusicStatusController.kt", "MusicStatusSheet.kt", "super_lyric.v4",
               "music_status_lyric", "状态栏偏移"]:
    check(needle in report, f"ROUND328 report missing: {needle}")

for path in [MODEL, STORE, CTRL, SHEET, REPO, PLAYER, MINE, APP_VERSION, OPEN_SOURCE]:
    check(brackets_balanced(read(path)), f"unbalanced brackets: {path.relative_to(ROOT)}")

print("R98 music status lyrics: all static contracts passed")
