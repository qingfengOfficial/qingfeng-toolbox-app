#!/usr/bin/env python3
"""R87 静态契约：歌词偏移持久化（单曲偏移 + 全部歌曲偏移）+ 播放页接线 + 文档/长程节点。

不运行 Gradle、不使用平台浏览器；只做源码/文案/字面量与 Python 镜像纯函数核对。
"""
from pathlib import Path
import json
import re
import sys

ROOT = Path(__file__).resolve().parent.parent
JAVA = ROOT / "app/src/main/java/com/toolbox/allinone"
MEDIA = JAVA / "media"
PLAYER = MEDIA / "MediaPlayerScreen.kt"
STORE = MEDIA / "LyricsOffsetStore.kt"
TOOLS = JAVA / "ui/screens/ToolsScreen.kt"
APP_VERSION = JAVA / "core/AppVersion.kt"
OPEN_SOURCE = JAVA / "ui/screens/OpenSourceScreen.kt"
README = ROOT / "README.md"
VOYAGE_ZH = Path("/home/user/voyage-1.1.5-apktool/res/values-b+zh+Hans/strings.xml")

errors: list[str] = []


def check(condition: bool, message: str) -> None:
    if not condition:
        errors.append(message)


def read(path: Path) -> str:
    return path.read_text(encoding="utf-8")


def strip_kotlin_strings_and_comments(src: str) -> str:
    out: list[str] = []
    i = 0
    n = len(src)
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
        if ch == '"':
            i += 1
            while i < n:
                if src[i] == "\\":
                    i += 2
                    continue
                if src[i] == '"':
                    i += 1
                    break
                i += 1
            out.append('""')
            continue
        if ch == "'":
            i += 1
            while i < n:
                if src[i] == "\\":
                    i += 2
                    continue
                if src[i] == "'":
                    i += 1
                    break
                i += 1
            out.append("''")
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
    start = src.index("val toolItems = listOf(")
    end = src.index("data class ToolBundle")
    return src[start:end].count("ToolItem(")


def voyage_strings() -> dict[str, str]:
    text = read(VOYAGE_ZH)
    result: dict[str, str] = {}
    for match in re.finditer(r'<string name="([^"]+)">(.*?)</string>', text):
        name, value = match.group(1), match.group(2)
        value = value.replace("\\'", "'").replace("\\\"", '"').replace("&amp;", "&")
        result[name] = value
    return result


# ---------- Python 镜像：歌词偏移纯函数 ----------

MAX_OFFSET_MS = 10_000
STEP_MS = 200
MAX_TRACKS = 500
MAX_KEY_LENGTH = 512


def sanitize(global_ms: int, tracks: dict[str, int]) -> tuple[int, dict[str, int]]:
    clean: dict[str, int] = {}
    for raw_key, raw_value in tracks.items():
        key = str(raw_key).strip()[:MAX_KEY_LENGTH]
        if not key:
            continue
        value = max(-MAX_OFFSET_MS, min(MAX_OFFSET_MS, int(raw_value)))
        if value == 0:
            continue
        clean[key] = value
        if len(clean) >= MAX_TRACKS:
            break
    return max(-MAX_OFFSET_MS, min(MAX_OFFSET_MS, int(global_ms))), clean


def track_offset(tracks: dict[str, int], key: str) -> int:
    return tracks.get(key, 0)


def effective_offset(global_ms: int, tracks: dict[str, int], key: str) -> int:
    g = max(-MAX_OFFSET_MS, min(MAX_OFFSET_MS, int(global_ms)))
    t = max(-MAX_OFFSET_MS, min(MAX_OFFSET_MS, track_offset(tracks, key)))
    return max(-MAX_OFFSET_MS, min(MAX_OFFSET_MS, g + t))


def adjust_global(global_ms: int, tracks: dict[str, int], delta_ms: int) -> tuple[int, dict[str, int]]:
    return sanitize(global_ms + delta_ms, tracks)


def adjust_track(global_ms: int, tracks: dict[str, int], key: str, delta_ms: int) -> tuple[int, dict[str, int]]:
    safe_key = key.strip()[:MAX_KEY_LENGTH]
    if not safe_key:
        return sanitize(global_ms, tracks)
    nxt = dict(tracks)
    value = max(-MAX_OFFSET_MS, min(MAX_OFFSET_MS, track_offset(tracks, safe_key) + delta_ms))
    if value == 0:
        nxt.pop(safe_key, None)
    else:
        nxt[safe_key] = value
    return sanitize(global_ms, nxt)


def clear_track(global_ms: int, tracks: dict[str, int], key: str) -> tuple[int, dict[str, int]]:
    nxt = dict(tracks)
    nxt.pop(key.strip()[:MAX_KEY_LENGTH], None)
    return sanitize(global_ms, nxt)


def clear_all_tracks(global_ms: int) -> tuple[int, dict[str, int]]:
    return sanitize(global_ms, {})


def lyrics_track_key(uri: str | None, title: str, artist: str) -> str:
    raw_uri = (uri or "").strip()
    if raw_uri.startswith("content://") or raw_uri.startswith("file://"):
        return "uri:" + raw_uri
    normalized_title = title.strip().lower()
    normalized_artist = artist.strip().lower()
    if normalized_title:
        return f"song:{normalized_title}|{normalized_artist}"
    if raw_uri:
        return "uri:" + raw_uri
    return "unknown"


def format_seconds(ms: int) -> str:
    return f"{abs(ms) / 1000:.1f}"


def format_signed(ms: int) -> str:
    sign = "+" if ms > 0 else ("-" if ms < 0 else "")
    return f"{sign}{format_seconds(ms)}s"


def format_label(ms: int) -> str:
    if ms == 0:
        return "未调整"
    if ms > 0:
        return f"延后 {format_seconds(ms)} 秒"
    return f"提前 {format_seconds(ms)} 秒"


def format_count(count: int) -> str:
    return f"已调整 {max(0, int(count))} 首"


def encode_json(global_ms: int, tracks: dict[str, int]) -> str:
    g, clean = sanitize(global_ms, tracks)
    return json.dumps({"globalMs": g, "trackOffsets": clean}, ensure_ascii=False)


def decode_json(raw: str) -> tuple[int, dict[str, int]]:
    try:
        obj = json.loads(raw)
        if not isinstance(obj, dict):
            return 0, {}
        g = int(obj.get("globalMs", 0) or 0)
        raw_tracks = obj.get("trackOffsets", {})
        tracks = {}
        if isinstance(raw_tracks, dict):
            for key, value in raw_tracks.items():
                try:
                    tracks[str(key)] = int(value)
                except (TypeError, ValueError):
                    tracks[str(key)] = 0
        return sanitize(g, tracks)
    except Exception:
        return 0, {}


# ---------- 1. Voyage 1.1.5 字符串 ----------

voyage = voyage_strings()
expected_voyage = {
    "music_lyrics_offset_clear_confirm": "清除全部单曲偏移？",
    "music_lyrics_offset_earlier": "歌词提前",
    "music_lyrics_offset_earlier_value": "提前 %1$s 秒",
    "music_lyrics_offset_global": "全部歌曲偏移",
    "music_lyrics_offset_later": "歌词延后",
    "music_lyrics_offset_later_value": "延后 %1$s 秒",
    "music_lyrics_offset_none": "未调整",
    "music_lyrics_offset_track": "调整歌词时间",
    "music_lyrics_offset_tracks": "单曲偏移",
    "music_lyrics_offset_tracks_count": "已调整 %1$d 首",
}
for key, value in expected_voyage.items():
    check(voyage.get(key) == value, f"Voyage string changed/missing: {key}")

# ---------- 2. 纯函数镜像 ----------

check(lyrics_track_key("content://media/1", "晚风", "歌手") == "uri:content://media/1", "local content uri key")
check(lyrics_track_key(" file:///music/a.flac ", "A", "B") == "uri:file:///music/a.flac", "local file uri key")
check(lyrics_track_key("https://cdn.example/1.mp3", "  晚风 ", " 歌手A ") == "song:晚风|歌手a", "online normalized key")
check(
    lyrics_track_key("https://qq.example/1.mp3", "晚风", "歌手A")
    == lyrics_track_key("https://netease.example/2.mp3", "晚风", "歌手A"),
    "same song across sources should share track offset key",
)
check(lyrics_track_key("https://cdn.example/1.mp3", "", "歌手A") == "uri:https://cdn.example/1.mp3", "blank title falls back to uri")
check(lyrics_track_key("", "", "") == "unknown", "all blank falls back to unknown")
check(lyrics_track_key("content://media/1", "", "") == "uri:content://media/1", "local uri without title")

g, t = sanitize(25_000, {"a": 999_999, "b": -999_999, "zero": 0, "  ": 300, " k ": 200})
check(g == MAX_OFFSET_MS, "global clamp +10s")
check(t == {"a": MAX_OFFSET_MS, "b": -MAX_OFFSET_MS, "k": 200}, "track clamp/drop zero/trim key")

many = {f"k{i}": 100 for i in range(MAX_TRACKS + 25)}
_, capped = sanitize(0, many)
check(len(capped) == MAX_TRACKS, "max 500 tracks")
long_key = "x" * 800
_, trimmed = sanitize(0, {long_key: 200})
check(list(trimmed)[0] == "x" * MAX_KEY_LENGTH, "key length trim 512")

check(effective_offset(0, {}, "a") == 0, "no offset")
check(effective_offset(300, {"a": -200}, "a") == 100, "global + track")
check(effective_offset(300, {"a": -200}, "b") == 300, "track isolation")
check(effective_offset(9_800, {"a": 500}, "a") == 10_000, "effective upper clamp")
check(effective_offset(-9_800, {"a": -500}, "a") == -10_000, "effective lower clamp")

g, t = adjust_track(500, {}, "a", STEP_MS)
check(g == 500 and t == {"a": 200}, "adjust track +0.2s keeps global")
g, t = adjust_track(g, t, "a", -STEP_MS)
check(t == {}, "track returns to zero removes entry")
g, t = adjust_track(0, {"a": 9_900}, "a", STEP_MS)
check(t["a"] == MAX_OFFSET_MS, "track upper clamp")
g, t = adjust_track(0, {"a": -9_900}, "a", -STEP_MS)
check(t["a"] == -MAX_OFFSET_MS, "track lower clamp")
g, t = clear_track(400, {"a": 200, "b": -200}, "a")
check(g == 400 and t == {"b": -200}, "clear track preserves global and others")
g, t = clear_all_tracks(400)
check(g == 400 and t == {}, "clear all tracks preserves global")
g, t = adjust_global(9_900, {"a": 200}, STEP_MS)
check(g == MAX_OFFSET_MS and t == {"a": 200}, "adjust global clamps and keeps tracks")
g, t = sanitize(-25_000, {})
check(g == -MAX_OFFSET_MS, "global clamp -10s")

check(format_label(0) == "未调整", "label none")
check(format_label(200) == "延后 0.2 秒", "label later 0.2")
check(format_label(-200) == "提前 0.2 秒", "label earlier 0.2")
check(format_label(1000) == "延后 1.0 秒", "label later 1.0")
check(format_label(-2500) == "提前 2.5 秒", "label earlier 2.5")
check(format_signed(200) == "+0.2s" and format_signed(-200) == "-0.2s" and format_signed(0) == "0.0s", "signed format")
check(format_count(0) == "已调整 0 首" and format_count(3) == "已调整 3 首", "tracks count format")

raw = encode_json(500, {"a": 200, "zero": 0, "b": -200})
g, t = decode_json(raw)
check(g == 500 and t == {"a": 200, "b": -200}, "json roundtrip drops zero")
check(decode_json("{broken") == (0, {}), "corrupt json falls back to defaults")
check(decode_json("[]") == (0, {}), "non-object json falls back")
check(decode_json('{"globalMs": 99999, "trackOffsets": {"a": 100000}}') == (MAX_OFFSET_MS, {"a": MAX_OFFSET_MS}), "decode clamps")

# ---------- 3. Kotlin 源码契约 ----------

for path in [STORE, PLAYER]:
    check(path.exists(), f"missing source: {path.relative_to(ROOT)}")
store = read(STORE)
store_plain = store.replace("\\$", "$")  # Kotlin 字符串里 "%1\$d" 的求值结果就是 "%1$d"
player = read(PLAYER)
store_code = strip_kotlin_strings_and_comments(store)
player_code = strip_kotlin_strings_and_comments(player)

for key, value in expected_voyage.items():
    check(value in store_plain, f"LyricsOffsetStore missing Voyage text: {key} -> {value}")
check("object LyricsOffsetText" in store and "object LyricsOffsetStore" in store, "store objects missing")
check("data class LyricsOffsetSettings" in store, "settings data class missing")
check('PREFS = "qf_lyrics_offset_v1"' in store and 'KEY = "offsets_json"' in store, "SharedPreferences names missing")
check("MAX_OFFSET_MS = 10_000" in store and "STEP_MS = 200" in store, "offset constants missing")
check("MAX_TRACKS = 500" in store and "MAX_KEY_LENGTH = 512" in store, "track limits missing")
check("getOrDefault(LyricsOffsetSettings())" in store, "corrupt storage fallback missing")
check("fun encode(" in store and "fun decode(" in store, "json codec missing")
check("fun effectiveOffset(" in store and "fun adjustTrack(" in store and "fun adjustGlobal(" in store, "adjust APIs missing")
check("fun clearTrack(" in store and "fun clearAllTracks(" in store, "clear APIs missing")
for banned in ["java.net", "HttpURLConnection", "okhttp", "URL(", "http://", "https://", "Retrofit"]:
    check(banned not in store_code and banned not in store, f"LyricsOffsetStore must stay offline, found: {banned}")
check("content://" in store and "file://" in store and "song:$normalizedTitle|$normalizedArtist" in store, "track key normalization contract")

check("LyricsOffsetStore.load(context)" in player, "player must load persisted offsets")
check("LyricsOffsetStore.save(context, safe)" in player, "player must save offsets")
check("lyricsTrackKey(audioUri.toString(), state.title, state.artist)" in player, "player must derive track key")
check("offsetSettings.effectiveOffset(trackKey)" in player, "player must use effective offset")
check("offsetSettings.adjustTrack(trackKey" in player, "player quick buttons must adjust track offset")
check("offsetSettings.clearTrack(trackKey)" in player, "player reset must clear track offset")
check("settings.adjustGlobal(" in player and "settings.withGlobal(0)" in player, "dialog must adjust/reset global offset")
check("offsetSettings.clearAllTracks()" in player, "clear-all confirmation must call clearAllTracks")
check("showOffsetDialog = true" in player and "showClearOffsetsConfirm = true" in player, "dialog entry points missing")
check("LyricsOffsetText.CLEAR_CONFIRM" in player and "LyricsOffsetText.SETTINGS" in player, "dialog labels missing")
check("LyricsOffsetSettingsDialog(" in player and "LyricsOffsetAdjustBlock(" in player, "offset dialog composables missing")
check("formatLyricsOffsetSigned(lyricOffsetMs)" in player and "formatLyricsOffsetLabel(trackOffsetMs)" in player, "offset labels missing")
check("displayedLyrics = remember(lyrics, lyricOffsetMs)" in player, "displayedLyrics must stay keyed on effective offset")
check("onInfo(lyricInfo.copy(offsetMs = lyricOffsetMs))" in player, "onInfo must receive effective offset")
check("var lyricOffsetMs by rememberSaveable" not in player, "old in-memory lyricOffsetMs must be removed")
check("lyricOffsetMs = (lyricOffsetMs" not in player and "lyricOffsetMs = 0" not in player, "lyricOffsetMs must come from persisted settings")
check('TrackInfoRow("时间偏移"' in player, "settings panel offset row missing")
check(player.count("LyricsOffsetSettingsDialog(") == 2, "LyricsOffsetSettingsDialog should have one declaration and one call")

# ---------- 4. 文档 / 公告 / 开源页 / 版本 ----------

app_version = read(APP_VERSION)
r87_id = "v2_6_lyrics_offset_r87_2026_12_25"
r86_id = "v2_6_music_daily_picks_r86_2026_12_25"
check(r87_id in app_version and r86_id in app_version, "R87/R86 announcement ids missing")
check(app_version.find(r87_id) < app_version.find(r86_id), "R87 announcement must be above R86")
check("2.6 增强：歌词偏移持久化（单曲 + 全局）" in app_version, "R87 announcement title missing")
check("ANNOUNCEMENT_BODY_2026_12_25_R87" in app_version and "CHANGELOG_v2.6_R87.md" in app_version, "R87 announcement body missing")
check("未新增工具（工具中心仍 125 项）" in app_version, "R87 announcement should state tool count unchanged")
check("版本号仍为 2.6 / versionCode 26" in app_version, "R87 announcement should keep version 2.6/26")
check("未运行 Gradle 编译与打包" in app_version, "R87 announcement should disclose no Gradle")
check('NAME = "2.6"' in app_version and "CODE = 26" in app_version, "AppVersion must stay 2.6/26")

open_source = read(OPEN_SOURCE)
r87_group = "R87 Voyage 1.1.5 歌词偏移持久化"
r86_group = "R86 Voyage 1.1.5 音乐每日推荐"
check(r87_group in open_source and r86_group in open_source, "OpenSource R87/R86 groups missing")
check(open_source.find(r87_group) < open_source.find(r86_group), "OpenSource R87 must be above R86")
check("music_lyrics_offset_*" in open_source and "不联网" in open_source, "OpenSource R87 description missing key bounds")

readme = read(README)
check(
    re.search(r"当前版本（v2\.6 / versionCode 26，R(8[7-9]|9\d+|1\d{2,}) 持续增强）", readme) is not None,
    "README version header should stay v2.6/26 and be at least R87",
)
check(readme.find("R87 增强（Voyage 1.1.5 歌词偏移持久化）") < readme.find("R86 增强（Voyage 1.1.5 音乐每日推荐）"), "README R87 must be above R86")
check("CHANGELOG_v2.6_R87.md" in readme and "reports/ROUND317_R87_VOYAGE_LYRICS_OFFSET_20261225.md" in readme, "README R87 doc links missing")
check("未新增工具（工具中心仍 125 项）" in readme, "README R87 tool count note missing")

tools_src = read(TOOLS)
check(count_tool_items(tools_src) == 125, "tool count must remain 125")
gradle = read(ROOT / "app/build.gradle.kts")
check("versionCode = 26" in gradle and 'versionName = "2.6"' in gradle, "app version must stay 2.6/26")

# ---------- 5. 变更记录 / 报告 / 经验 ----------

changelog = ROOT / "CHANGELOG_v2.6_R87.md"
report = ROOT / "reports/ROUND317_R87_VOYAGE_LYRICS_OFFSET_20261225.md"
ex = Path("/home/user/.doubao/agent_mode/workspace/experience/qingfeng-toolbox-r87-lyrics-offset.md")
for path in [changelog, report, ex]:
    check(path.exists(), f"missing R87 doc/experience: {path}")
if changelog.exists():
    cl = read(changelog)
    for needle in ["R87", "歌词偏移", "LyricsOffsetStore.kt", "MediaPlayerScreen.kt", "未运行 Gradle", "未编译", "music_lyrics_offset", "未新增工具", "125"]:
        check(needle in cl, f"CHANGELOG R87 missing: {needle}")
if report.exists():
    rp = read(report)
    for needle in ["ROUND317", "R87", "LyricsOffsetStore.kt", "MediaPlayerScreen.kt", "test_round317_lyrics_offset.py", "未运行 Gradle", "未使用平台浏览器", "限制"]:
        check(needle in rp, f"R87 report missing: {needle}")
if ex.exists():
    ex_text = read(ex)
    for needle in ["R87", "LyricsOffsetStore.kt", "MediaPlayerScreen.kt", "踩坑记录", "未编译"]:
        check(needle in ex_text, f"R87 experience missing: {needle}")

# ---------- 6. 词法括号配平 ----------

for path in [STORE, PLAYER, APP_VERSION, OPEN_SOURCE, TOOLS]:
    check(brackets_balanced(read(path)), f"brackets not balanced: {path.relative_to(ROOT)}")

# ---------- 7. 长程图谱 / 门禁状态节点 ----------

graph_path = ROOT / ".long-horizon/brain/graph-index.json"
loop_path = ROOT / ".long-horizon/loop-state.json"
for path in [graph_path, loop_path]:
    check(path.exists(), f"missing long-horizon file: {path}")
if graph_path.exists():
    graph = json.loads(read(graph_path))
    raw_nodes = graph.get("nodes", {})
    node_ids = set(raw_nodes.keys()) if isinstance(raw_nodes, dict) else {node.get("id") for node in raw_nodes}
    for node_id in ["task-20261225-r87lyrics", "decision-20261225-e87a01", "pattern-20261225-g87c03", "milestone-20261225-h87d04"]:
        check(node_id in node_ids, f"R87 node missing in graph-index: {node_id}")
if loop_path.exists():
    loop_doc = json.loads(read(loop_path))
    loop = loop_doc.get("loop", loop_doc)
    check(loop.get("status") == "complete", "loop-state should be complete after R87")
    checks = loop.get("completion_checks", [])
    check(len(checks) >= 4 and all(bool(item.get("passed")) for item in checks), "R87 completion_checks must all pass")
for node in [
    ".long-horizon/brain/tasks/task-20261225-r87lyrics.md",
    ".long-horizon/brain/decisions/decision-20261225-e87a01.md",
    ".long-horizon/brain/patterns/pattern-20261225-g87c03.md",
    ".long-horizon/brain/milestones/milestone-20261225-h87d04.md",
]:
    check((ROOT / node).exists(), f"missing R87 brain node: {node}")

if errors:
    print(f"R87 lyrics offset: {len(errors)} check(s) failed", file=sys.stderr)
    for err in errors:
        print(f"  - {err}", file=sys.stderr)
    sys.exit(1)
print("R87 lyrics offset: all static contracts and mirrored pure-function checks passed")