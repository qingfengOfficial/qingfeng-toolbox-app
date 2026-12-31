#!/usr/bin/env python3
"""R92 静态契约：播放队列面板（查找 / 分组 / 上限 / 收藏存歌单）。

不运行 Gradle、不使用平台浏览器；只做源码/文案/字面量、Python 镜像纯函数与文档/长程节点核对。
"""
from pathlib import Path
import json
import re
import sys

ROOT = Path(__file__).resolve().parent.parent
JAVA = ROOT / "app/src/main/java/com/toolbox/allinone"
MEDIA = JAVA / "media"
MODEL = MEDIA / "MusicQueuePanel.kt"
SHEET = MEDIA / "MusicQueuePanelSheet.kt"
PREFETCHER = MEDIA / "MusicQueuePrefetcher.kt"
PLAYER = MEDIA / "MediaPlayerScreen.kt"
REPO = JAVA / "data/media/MediaPlaybackRepository.kt"
APP_VERSION = JAVA / "core/AppVersion.kt"
OPEN_SOURCE = JAVA / "ui/screens/OpenSourceScreen.kt"
TOOLS = JAVA / "ui/screens/ToolsScreen.kt"
README = ROOT / "README.md"
MANIFEST = ROOT / "app/src/main/AndroidManifest.xml"
GRADLE = ROOT / "app/build.gradle.kts"
R91_TEST = ROOT / "tools/test_round321_music_playlists.py"
VOYAGE_ZH = Path("/home/user/voyage-1.1.5-apktool/res/values-b+zh+Hans/strings.xml")

errors: list[str] = []


def check(condition: bool, message: str = "") -> None:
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


# ---------- Python 镜像：MusicQueuePanel 纯规则 ----------

ALLOWED_LIMITS = [0, 50, 100, 200, 500]
HANDLE_DP = 18
MIN_PANEL_DP = 340
DEFAULT_PANEL_DP = 360


def normalize_limit(value: int) -> int:
    return value if value in ALLOWED_LIMITS else 0


def append_capacity(current_size: int, limit: int) -> int | None:
    safe = normalize_limit(limit)
    if safe == 0:
        return None
    return max(safe - max(current_size, 0), 0)


def can_select_limit(limit: int, current_size: int) -> bool:
    safe = normalize_limit(limit)
    return safe == 0 or max(current_size, 0) <= safe


def limit_queue(queue: list[str], start_index: int, limit: int) -> tuple[list[str], int, int]:
    if not queue:
        return [], 0, 0
    safe_start = min(max(start_index, 0), len(queue) - 1)
    safe_limit = normalize_limit(limit)
    if safe_limit == 0 or len(queue) <= safe_limit:
        return list(queue), safe_start, 0
    if safe_start < safe_limit:
        window_start = 0
    else:
        window_start = min(safe_start - safe_limit + 1, len(queue) - safe_limit)
    sliced = list(queue[window_start:window_start + safe_limit])
    new_start = min(max(safe_start - window_start, 0), len(sliced) - 1)
    return sliced, new_start, len(queue) - len(sliced)


def matches(song: dict, query: str) -> bool:
    needle = query.strip().lower()
    if not needle:
        return True
    haystack = " ".join([song.get("title", ""), song.get("artist", ""), song.get("album", "")]).lower()
    return needle in haystack


def entries(queue: list[dict], current_index: int, query: str) -> dict[str, list[tuple[int, str]]]:
    valid = 0 <= current_index < len(queue)
    out = {"played": [], "now": [], "next": [], "others": []}
    for index, song in enumerate(queue):
        if not matches(song, query):
            continue
        if not valid:
            out["others"].append((index, "OTHERS"))
        elif index < current_index:
            out["played"].append((index, "PLAYED"))
        elif index == current_index:
            out["now"].append((index, "NOW"))
        elif index == current_index + 1:
            out["next"].append((index, "NEXT"))
        else:
            out["others"].append((index, "OTHERS"))
    return out


def flatten_groups(groups: dict[str, list[tuple[int, str]]]) -> list[tuple[int, str]]:
    return groups["played"] + groups["now"] + groups["next"] + groups["others"]


def locate_row(queue: list[dict], current_index: int, query: str = "") -> int:
    if not (0 <= current_index < len(queue)):
        return -1
    for position, (index, _) in enumerate(flatten_groups(entries(queue, current_index, query))):
        if index == current_index:
            return position
    return -1


def clamp_panel_width(requested: int, screen_width: int) -> int:
    max_width = max(screen_width - HANDLE_DP, 240)
    min_width = min(MIN_PANEL_DP, max_width)
    return min(max(requested, min_width), max_width)


def default_panel_width(screen_width: int) -> int:
    return clamp_panel_width(DEFAULT_PANEL_DP, screen_width)


def min_panel_width(screen_width: int) -> int:
    return min(MIN_PANEL_DP, max(screen_width - HANDLE_DP, 240))


# ---------- 1. Voyage 18 条文案逐字 ----------

VOYAGE = voyage_strings()
TEXT_MAP = {
    "CLEAR": "music_queue_clear",
    "DIVIDER": "music_queue_divider",
    "EMPTY": "music_queue_empty",
    "FILL_FAILED": "music_queue_fill_failed",
    "FILTER": "music_queue_filter",
    "FULL": "music_queue_full",
    "LIMIT": "music_queue_limit",
    "LIMIT_UNLIMITED": "music_queue_limit_unlimited",
    "LOCATE": "music_queue_locate",
    "NEXT": "music_queue_next",
    "NOW": "music_queue_now",
    "OTHERS": "music_queue_others",
    "PLAYED": "music_queue_played",
    "REMOVE": "music_queue_remove",
    "REORDER": "music_queue_reorder",
    "SAVE": "music_queue_save",
    "SAVE_PLAYLIST": "music_queue_save_playlist",
}
model_src = read(MODEL)
sheet_src = read(SHEET)
check(len(VOYAGE) > 0, "Voyage zh strings not loaded")
for const_name, key in TEXT_MAP.items():
    expected = VOYAGE.get(key, "")
    check(bool(expected), f"missing Voyage string: {key}")
    escaped = expected.replace("$", "\\$")
    check(f'const val {const_name} = "{escaped}"' in model_src,
          f"MusicQueueText.{const_name} mismatch for {key}")
limit_template = VOYAGE.get("music_queue_limit_reached", "").replace("$", "\\$")
check(f'String.format(Locale.ROOT, "{limit_template}", limit)' in model_src,
      "limitReached template mismatch for music_queue_limit_reached")
check(len([k for k in VOYAGE if k.startswith("music_queue_")]) == 18,
      "Voyage music_queue_* count should be 18")

# ---------- 2. 纯规则镜像断言 ----------

check(normalize_limit(0) == 0 and normalize_limit(50) == 50 and normalize_limit(500) == 500,
      "normalizeLimit must keep allowed values")
check(normalize_limit(17) == 0 and normalize_limit(-1) == 0 and normalize_limit(9999) == 0,
      "normalizeLimit must fall back to unlimited for unknown values")
check(ALLOWED_LIMITS == [0, 50, 100, 200, 500], "allowed limits drift")

check(append_capacity(0, 0) is None, "unlimited capacity is None")
check(append_capacity(120, 0) is None, "unlimited ignores size")
check(append_capacity(49, 50) == 1, "capacity 50-49")
check(append_capacity(50, 50) == 0, "capacity full")
check(append_capacity(80, 50) == 0, "capacity over limit clamps 0")
check(append_capacity(-5, 50) == 50, "negative current size clamps 0")
check(append_capacity(10, 17) is None, "invalid limit treated unlimited")

check(can_select_limit(50, 50) is True and can_select_limit(50, 51) is False,
      "canSelectLimit boundary")
check(can_select_limit(0, 999) is True, "unlimited always selectable")
check(can_select_limit(500, 120) is True, "large limit selectable")

q120 = [f"song{i}" for i in range(120)]
for start, expect in [(0, 0), (49, 49), (50, 49), (80, 49), (119, 49)]:
    sliced, new_start, dropped = limit_queue(q120, start, 50)
    check(len(sliced) == 50 and dropped == 70, f"limitQueue size/dropped start={start}")
    check(new_start == expect, f"limitQueue newStart start={start} got={new_start}")
    check(sliced[new_start] == f"song{start}", f"limitQueue must keep current song start={start}")
check(limit_queue(q120, 80, 50)[0] == q120[31:81], "limitQueue window 31..81")
check(limit_queue(q120, 119, 50)[0] == q120[70:120], "limitQueue window 70..120")
check(limit_queue(q120, 0, 50)[0] == q120[0:50], "limitQueue window 0..50")
same, same_start, same_dropped = limit_queue(q120, 80, 500)
check(same == q120 and same_start == 80 and same_dropped == 0, "limitQueue under limit unchanged")
allq, all_start, all_dropped = limit_queue(q120, 119, 0)
check(allq == q120 and all_start == 119 and all_dropped == 0, "limitQueue unlimited unchanged")
empty_q, empty_start, empty_dropped = limit_queue([], 3, 50)
check(empty_q == [] and empty_start == 0 and empty_dropped == 0, "limitQueue empty")
out_start_q, out_start_idx, _ = limit_queue(q120, 999, 50)
check(out_start_q == q120[70:120] and out_start_idx == 49, "limitQueue clamps invalid start")
neg_start_q, neg_start_idx, _ = limit_queue(q120, -3, 50)
check(neg_start_q == q120[0:50] and neg_start_idx == 0, "limitQueue clamps negative start")

songs = [
    {"title": "Alpha", "artist": "Singer A", "album": "Album X"},
    {"title": "Beta", "artist": "Singer B", "album": "Album Y"},
    {"title": "Gamma", "artist": "Singer C", "album": "Album Z"},
    {"title": "Delta", "artist": "Singer D", "album": "Album X"},
    {"title": "Epsilon", "artist": "Singer E", "album": "Album W"},
]
g = entries(songs, 2, "")
check([i for i, _ in g["played"]] == [0, 1], "played group")
check([i for i, _ in g["now"]] == [2], "now group")
check([i for i, _ in g["next"]] == [3], "next group")
check([i for i, _ in g["others"]] == [4], "others group")
check(flatten_groups(g) == [(0, "PLAYED"), (1, "PLAYED"), (2, "NOW"), (3, "NEXT"), (4, "OTHERS")],
      "flatten order for current=2")
check([i for i, _ in entries(songs, 0, "")["played"]] == [], "no played at current=0")
check([i for i, _ in entries(songs, 0, "")["next"]] == [1], "next at current=0")
check([i for i, _ in entries(songs, 0, "")["others"]] == [2, 3, 4], "others at current=0")
check([i for i, _ in entries(songs, 4, "")["played"]] == [0, 1, 2, 3], "played at last")
check(entries(songs, 4, "")["next"] == [] and entries(songs, 4, "")["others"] == [], "tail at last")
invalid = entries(songs, -1, "")
check([i for i, _ in invalid["others"]] == [0, 1, 2, 3, 4], "invalid current => all others")
check(entries(songs, 0, "  gamma ").get("now") == [] and
      entries(songs, 0, "  gamma ").get("others") == [(2, "OTHERS")],
      "query trims and matches title case-insensitively")
check(entries(songs, 2, "album x")["played"] == [(0, "PLAYED")] and
      entries(songs, 2, "album x")["next"] == [(3, "NEXT")],
      "query matches album across buckets")
check(entries(songs, 2, "singer e")["others"] == [(4, "OTHERS")], "query matches artist")
check(entries(songs, 2, "no-such-song") == {"played": [], "now": [], "next": [], "others": []},
      "query no match")
check(entries(songs, 2, "   ")["others"] == [(4, "OTHERS")], "blank query matches all")

check(locate_row(songs, 2) == 2, "locate current row at 2")
check(locate_row(songs, 2, "gamma") == 0, "locate filtered current becomes row 0")
check(locate_row(songs, 2, "delta") == -1, "locate -1 when current filtered out")
check(locate_row(songs, 99) == -1, "locate -1 invalid current")

check(clamp_panel_width(300, 360) == 340, "clamp low on 360")
check(clamp_panel_width(500, 360) == 342, "clamp high on 360")
check(default_panel_width(360) == 342 and min_panel_width(360) == 340, "default on 360")
check(clamp_panel_width(500, 800) == 500 and clamp_panel_width(100, 800) == 340,
      "clamp on 800")
check(default_panel_width(800) == 360 and min_panel_width(800) == 340, "default on 800")
check(clamp_panel_width(500, 320) == 302 and default_panel_width(320) == 302,
      "narrow screen clamp")
check(clamp_panel_width(100, 200) == 240, "tiny screen floor 240")

# fill status: attempted && !resolvedAny
def fill_failed(attempted: bool, resolved_any: bool) -> bool:
    return attempted and not resolved_any

check(fill_failed(False, False) is False, "no attempt => not failed")
check(fill_failed(True, False) is True, "attempted with no resolved => failed")
check(fill_failed(True, True) is False, "attempted with resolved => not failed")
check(fill_failed(False, True) is False, "resolved without attempted => not failed")

# ---------- 3. 纯模型源码契约 ----------

for needle in [
    "object MusicQueueText",
    "object MusicQueueRules",
    "val ALLOWED_LIMITS: List<Int> = listOf(0, 50, 100, 200, 500)",
    "const val PANEL_HANDLE_WIDTH_DP = 18",
    "const val MIN_PANEL_WIDTH_DP = 340",
    "const val DEFAULT_PANEL_WIDTH_DP = 360",
    "enum class QueueBucket",
    "PLAYED,", "NOW,", "NEXT,", "OTHERS,",
    "data class QueueEntry",
    "data class QueueGroups",
    "data class LimitedQueue",
    "fun normalizeLimit(value: Int): Int",
    "fun appendCapacity(currentSize: Int, limit: Int): Int?",
    "fun canSelectLimit(limit: Int, currentSize: Int): Boolean",
    "fun limitQueue(queue: List<QueueSong>, startIndex: Int, limit: Int): LimitedQueue",
    "fun matches(song: QueueSong, query: String): Boolean",
    "fun entries(queue: List<QueueSong>, currentIndex: Int, query: String): QueueGroups",
    "fun locateRow(queue: List<QueueSong>, currentIndex: Int, query: String = \"\"): Int",
    "fun clampPanelWidth(requestedDp: Int, screenWidthDp: Int): Int",
    "fun defaultPanelWidthDp(screenWidthDp: Int): Int",
    "object MusicQueueFillStatus",
    "MutableStateFlow(false)",
    "val failed: StateFlow<Boolean> = _failed",
    "fun reset()",
    "fun finish(attempted: Boolean, resolvedAny: Boolean)",
    "_failed.value = attempted && !resolvedAny",
    "label(bucket: QueueBucket): String",
    "QueueBucket.PLAYED -> PLAYED",
    "QueueBucket.NOW -> NOW",
    "QueueBucket.NEXT -> NEXT",
    "QueueBucket.OTHERS -> OTHERS",
    "Locale.ROOT",
    "String.format(Locale.ROOT, \"播放队列已达上限 %1\\$d 首\", limit)",
]:
    check(needle in model_src, f"MusicQueuePanel.kt missing: {needle}")

for line in model_src.splitlines():
    stripped = line.strip()
    if stripped.startswith("import "):
        check(stripped in {
            "import java.util.Locale",
            "import kotlinx.coroutines.flow.MutableStateFlow",
            "import kotlinx.coroutines.flow.StateFlow",
        }, f"MusicQueuePanel.kt unexpected import: {stripped}")
check("android." not in model_src and "androidx." not in model_src,
      "MusicQueuePanel.kt must stay Android-free")
check("Voyage" not in model_src, "MusicQueuePanel.kt must not mention reference brand")
check("Voyage" not in sheet_src, "MusicQueuePanelSheet.kt must not mention reference brand")

# 17 个静态常量 + 模板函数在模型/界面中实际引用
all_code = model_src + "\n" + sheet_src
for const_name in list(TEXT_MAP.keys()):
    check(f"const val {const_name} =" in model_src,
          f"MusicQueueText missing constant {const_name}")
    check(all_code.count(const_name) >= 2, f"MusicQueueText.{const_name} must be referenced")
check("MusicQueueText.limitReached(" in sheet_src, "limitReached must be used in sheet")
check("limitReached(limit)" in sheet_src and "limitReached(option)" in sheet_src,
      "limitReached must be used for full hint and selection guard")

# ---------- 4. 界面 / 仓库 / 预取 / 播放页接线契约 ----------

for needle in [
    "object MusicQueueLimitStore",
    "private const val PREFS = \"qf_music_queue_panel\"",
    "private const val KEY_LIMIT = \"queue_limit\"",
    "private const val KEY_WIDTH = \"panel_width_dp\"",
    "MusicQueueRules.normalizeLimit",
    "MusicQueueRules.clampPanelWidth",
    "fun favoriteQueueSongs(context: Context, queue: List<QueueSong>): Int",
    "getSharedPreferences(\"qf_media\", Context.MODE_PRIVATE)",
    "fav_${song.uri.hashCode()}",
    "MusicFavorites.load(context)",
    "MusicFavorites.save(context, online)",
    "MusicApiClient.songIdForUrl(context, song.uri)",
    "fun MusicQueuePanelSheet(",
    "Dialog(",
    "DialogProperties(usePlatformDefaultWidth = false)",
    "detectDragGestures(",
    "MusicQueueText.DIVIDER",
    ".width(panelWidth)",
    ".fillMaxHeight()",
    "MusicQueueLimitStore.saveWidth(context, panelWidth.value.toInt())",
    "MusicQueueRules.entries(queue, currentIndex, query)",
    "listState.animateScrollToItem(position)",
    "MusicQueueRules.locateRow(latestQueue, currentIndex, \"\")",
    "OutlinedTextField(",
    "MusicQueueText.FILTER",
    "MusicQueueRules.ALLOWED_LIMITS.forEach",
    "MusicQueueRules.canSelectLimit(option, queue.size)",
    "MusicQueueLimitStore.save(context, option)",
    "MusicQueueText.FULL",
    "MusicQueueText.FILL_FAILED",
    "MusicQueueFillStatus.failed.collectAsState()",
    "detectDragGesturesAfterLongPress(",
    "MusicQueueText.REORDER",
    "MusicQueueText.REMOVE",
    "delay(3000)",
    "pendingRemoveUri = null",
    "onRemove(index)",
    "confirmClear = true",
    "MusicQueueText.CLEAR",
    "LocalPlaylistRepository(context)",
    "MusicPlaylistRules.defaultName(repo.all().map { it.name })",
    "repo.create(name = name, songs = queue.map { it.uri })",
    "MusicPlaylistText.created(created.name)",
    "MusicQueueText.PLAYLIST_NAME_DUPLICATE",
    "MusicQueueText.SAVE",
    "MusicQueueText.SAVE_PLAYLIST",
    "MusicQueuesText.TITLE",
    "onOpenQueues",
]:
    check(needle in sheet_src, f"MusicQueuePanelSheet.kt missing: {needle}")

check("private fun QueueSheet(" not in read(PLAYER), "old inline QueueSheet must be removed")
player_src = read(PLAYER)
check("MusicQueuePanelSheet(" in player_src, "MediaPlayerScreen must call MusicQueuePanelSheet")
check("queue = state.queue" in player_src and "currentIndex = state.queueIndex" in player_src,
      "MediaPlayerScreen must pass queue/currentIndex")
for needle in ["onOpenQueues =", "onDismiss = { showQueue = false }", "showQueue = true"]:
    check(needle in player_src, f"MediaPlayerScreen queue wiring missing: {needle}")

repo_src = read(REPO)
for needle in [
    "import com.toolbox.allinone.media.MusicQueueFillStatus",
    "import com.toolbox.allinone.media.MusicQueueLimitStore",
    "import com.toolbox.allinone.media.MusicQueueRules",
    "MusicQueueFillStatus.reset()",
    "MusicQueueRules.limitQueue(queue, startIndex, MusicQueueLimitStore.load(appContext))",
    "val start = limited.startIndex.coerceIn(0, effectiveQueue.size - 1)",
    "MusicQueueRules.appendCapacity(current.queue.size, MusicQueueLimitStore.load(appContext))",
    ".let { list -> if (capacity == null) list else list.take(capacity) }",
]:
    check(needle in repo_src, f"MediaPlaybackRepository.kt missing: {needle}")

prefetch_src = read(PREFETCHER)
for needle in [
    "MusicQueueFillStatus.reset()",
    "MusicQueueFillStatus.finish(attemptedAny, resolvedAny)",
    "MusicQueueRules.appendCapacity(media.state.value.queue.size, MusicQueueLimitStore.load(context))",
    "val planned = if (capacity == null) limited else limited.take(capacity)",
    "var attemptedAny = false",
    "var resolvedAny = false",
    "if (resolved.isNotEmpty()) resolvedAny = true",
    "val batchCapacity = MusicQueueRules.appendCapacity(",
    "val unique = if (batchCapacity == null) uniqueAll else uniqueAll.take(batchCapacity)",
]:
    check(needle in prefetch_src, f"MusicQueuePrefetcher.kt missing: {needle}")

# ---------- 5. 文档 / 公告 / 开源页 / 版本 / 工具数 ----------

check(count_tool_items(read(TOOLS)) == 125, "tool count must remain 125")
manifest_src = read(MANIFEST)
check("MusicQueue" not in manifest_src and "music_queue" not in manifest_src,
      "R92 must not add manifest components")
check("SYSTEM_ALERT_WINDOW" not in manifest_src, "R92 must not add overlay permission")
gradle = read(GRADLE)
check("versionCode = 26" in gradle and 'versionName = "2.6"' in gradle,
      "app version must stay 2.6/26")
check("music_queue" not in gradle, "R92 must not add build dependency/config")

app_version = read(APP_VERSION)
r92_id = "v2_6_music_queue_panel_r92_2026_12_25"
r91_id = "v2_6_music_playlists_r91_2026_12_25"
check(r92_id in app_version and r91_id in app_version, "R92/R91 announcement ids missing")
check(app_version.find(r92_id) < app_version.find(r91_id), "R92 announcement must be above R91")
check("2.6 增强：播放队列面板（查找 / 分组 / 上限 / 收藏存歌单）" in app_version,
      "R92 announcement title missing")
check("ANNOUNCEMENT_BODY_2026_12_25_R92" in app_version and "CHANGELOG_v2.6_R92.md" in app_version,
      "R92 announcement body missing")
for needle in [
    "18 条", "未新增工具（工具中心仍 125 项）", "版本号仍为 2.6 / versionCode 26",
    "未运行 Gradle 编译与打包", "MusicQueuePanel.kt", "MusicQueuePanelSheet.kt",
    "MediaPlayerScreen", "MediaPlaybackRepository", "MusicQueuePrefetcher",
    "不联网", "旧播放列表与续播记录保持兼容",
]:
    check(needle in app_version, f"R92 announcement missing: {needle}")
r92_announcement = app_version[app_version.index("ANNOUNCEMENT_BODY_2026_12_25_R92"):
                               app_version.index("ANNOUNCEMENT_BODY_2026_12_25_R91")]
check("%1$" not in r92_announcement, "R92 announcement must not contain unescaped placeholder dollars")

open_source = read(OPEN_SOURCE)
r92_group = "R92 Voyage 1.1.5 播放队列面板（查找 / 分组 / 上限 / 收藏存歌单）"
r91_group = "R91 Voyage 1.1.5 歌单管理（编辑 / 整理 / 批量选歌）"
check(r92_group in open_source and r91_group in open_source, "OpenSource R92/R91 groups missing")
check(open_source.find(r92_group) < open_source.find(r91_group), "OpenSource R92 must be above R91")
for needle in ["music_queue_*", "18 条", "MusicQueuePanel", "MusicQueuePanelSheet",
               "MediaPlaybackRepository", "MusicQueuePrefetcher", "不联网", "不新增权限/Service/依赖"]:
    check(needle in open_source, f"OpenSource R92 description missing: {needle}")

readme = read(README)
check(re.search(r"当前版本（v2\.6 / versionCode 26，R(?:9\d|1\d{2,}) 持续增强）", readme) is not None,
      "README version header not updated to R92+")
check(readme.find("R92 增强（Voyage 1.1.5 播放队列面板") <
      readme.find("R91 增强（Voyage 1.1.5 歌单管理"), "README R92 must be above R91")
check("CHANGELOG_v2.6_R92.md" in readme and
      "reports/ROUND322_R92_VOYAGE_MUSIC_QUEUE_PANEL_20261225.md" in readme,
      "README R92 doc links missing")
for needle in ["未新增工具（工具中心仍 125 项）", "未新增依赖/权限/Service/资产", "music_queue_*",
               "18 条", "MusicQueuePanel.kt", "MusicQueuePanelSheet.kt", "不联网",
               "旧播放列表与续播记录保持兼容"]:
    check(needle in readme, f"README R92 missing: {needle}")

r91_test = read(R91_TEST)
check("task-20261225-r9\\d" in r91_test or "task-\\d{8}-r\\d{2,}" in r91_test, "R91 test loop-state task check should allow R92+")

changelog = ROOT / "CHANGELOG_v2.6_R92.md"
report = ROOT / "reports/ROUND322_R92_VOYAGE_MUSIC_QUEUE_PANEL_20261225.md"
ex = Path("/home/user/.doubao/agent_mode/workspace/experience/qingfeng-toolbox-r92-music-queue-panel.md")
for path in [changelog, report, ex]:
    check(path.exists(), f"missing R92 doc/experience: {path}")
if changelog.exists():
    cl = read(changelog)
    for needle in ["R92", "MusicQueuePanel.kt", "MusicQueuePanelSheet.kt", "MediaPlayerScreen.kt",
                   "MediaPlaybackRepository.kt", "MusicQueuePrefetcher.kt", "未运行 Gradle", "未编译",
                   "music_queue_", "18 条", "未新增工具", "125", "不联网"]:
        check(needle in cl, f"CHANGELOG R92 missing: {needle}")
if report.exists():
    rp = read(report)
    for needle in ["ROUND322", "R92", "MusicQueuePanel.kt", "MusicQueuePanelSheet.kt",
                   "MediaPlayerScreen.kt", "MediaPlaybackRepository.kt", "MusicQueuePrefetcher.kt",
                   "test_round322_music_queue_panel.py", "未运行 Gradle", "未使用平台浏览器",
                   "限制", "18 条"]:
        check(needle in rp, f"R92 report missing: {needle}")
if ex.exists():
    ex_text = read(ex)
    for needle in ["R92", "MusicQueuePanel.kt", "MusicQueuePanelSheet.kt", "MusicQueuePrefetcher.kt",
                   "踩坑记录", "未编译"]:
        check(needle in ex_text, f"R92 experience missing: {needle}")

# ---------- 6. Kotlin 词法括号配平 ----------

for path in [MODEL, SHEET, PREFETCHER, PLAYER, REPO, APP_VERSION, OPEN_SOURCE]:
    check(brackets_balanced(read(path)), f"unbalanced brackets: {path.relative_to(ROOT)}")

# ---------- 7. 长程节点与 loop-state ----------

nodes = [
    "task-20261225-r92queue",
    "decision-20261225-e92a01",
    "pattern-20261225-g92c03",
    "milestone-20261225-h92d04",
]
graph_path = ROOT / ".long-horizon/brain/graph-index.json"
if graph_path.exists():
    graph = json.loads(read(graph_path))
    node_ids = set(graph.get("nodes", {}).keys())
    for node_id in nodes:
        check(node_id in node_ids, f"R92 node missing in graph-index: {node_id}")
    stats = graph.get("stats", {})
    check(stats.get("total_nodes", 0) >= 69 and stats.get("total_edges", 0) >= 114,
          "graph stats should reach 69 nodes / 114 edges after R92")
else:
    check(False, "graph-index.json missing")

loop_path = ROOT / ".long-horizon/loop-state.json"
if loop_path.exists():
    loop = json.loads(read(loop_path)).get("loop", {})
    check(loop.get("status") == "complete", "loop-state should be complete after R92")
    task_id = str(loop.get("task_id", ""))
    check(task_id == "task-20261225-r92queue" or re.match(r"task-\d{8}-r\d{2,}", task_id) is not None,
          "loop-state task_id should be R92 or later")
    checks = loop.get("completion_checks", [])
    check(len(checks) >= 4 and all(bool(item.get("passed")) for item in checks),
          "R92 completion_checks must all pass")
else:
    check(False, "loop-state.json missing")

for node in [
    ".long-horizon/brain/tasks/task-20261225-r92queue.md",
    ".long-horizon/brain/decisions/decision-20261225-e92a01.md",
    ".long-horizon/brain/patterns/pattern-20261225-g92c03.md",
    ".long-horizon/brain/milestones/milestone-20261225-h92d04.md",
]:
    check((ROOT / node).exists(), f"missing R92 brain node: {node}")

if errors:
    print(f"R92 music queue panel: {len(errors)} check(s) failed", file=sys.stderr)
    for error in errors:
        print(f"  - {error}", file=sys.stderr)
    sys.exit(1)
print("R92 music queue panel: all static contracts and mirrored pure-function checks passed")