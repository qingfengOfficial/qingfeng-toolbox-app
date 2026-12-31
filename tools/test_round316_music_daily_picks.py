#!/usr/bin/env python3
"""R86 静态契约：音乐每日推荐（本地口味画像）+ 页面/入口/文档/长程接线。

不运行 Gradle、不使用平台浏览器；只做源码/文案/字面量与 Python 镜像算法核对。
"""
from pathlib import Path
import re
import sys

ROOT = Path(__file__).resolve().parent.parent
JAVA = ROOT / "app/src/main/java/com/toolbox/allinone"
MEDIA = JAVA / "media"
MAIN = JAVA / "ui/MainScreen.kt"
ROUTES = JAVA / "ui/QfRoutes.kt"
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


# ---------- Python 镜像：风格/时段/哈希/选择 ----------

STYLE_KEYWORDS = [
    ("说唱", ["说唱", "嘻哈", "rap", "hip hop", "hip-hop"]),
    ("电子", ["电子", "edm", "techno", "house", "synth", "electronic"]),
    ("摇滚", ["摇滚", "rock"]),
    ("民谣", ["民谣", "folk"]),
    ("古风", ["古风", "国风", "古筝", "二胡", "琵琶"]),
    ("ACG", ["动漫", "二次元", "acg", "anime", "初音"]),
    ("爵士", ["爵士", "jazz"]),
    ("古典", ["古典", "classical", "交响", "协奏", "奏鸣"]),
    ("轻音乐", ["轻音乐", "纯音乐", "钢琴", "piano", "lofi", "lo-fi", "ambient"]),
    ("R&B", ["r&b", "节奏布鲁斯", "soul"]),
    ("流行", ["流行", "pop"]),
]


def infer_style(title: str, artist: str = "", album: str = "") -> str | None:
    text = f"{title} {artist} {album}".lower()
    for style, keywords in STYLE_KEYWORDS:
        if any(k in text for k in keywords):
            return style
    return None


def period_for_hour(hour: int) -> str:
    h = hour % 24
    if 5 <= h <= 10:
        return "清晨"
    if 11 <= h <= 16:
        return "午后"
    if 17 <= h <= 22:
        return "夜晚"
    return "深夜"


def stable_hash(value: str) -> int:
    h = 0
    for ch in value:
        h = (h * 31 + ord(ch)) & 0x7FFFFFFF
    return h


def order_pool(pool: list[dict], day_key: str, salt: int, avoid_keys: set[str]) -> list[dict]:
    def sort_key(item: dict):
        return (-item["score"], stable_hash(f"{day_key}|{salt}|{item['key']}"), item["key"])

    fresh = [x for x in pool if x["key"] not in avoid_keys]
    avoided = [x for x in pool if x["key"] in avoid_keys]
    return sorted(fresh, key=sort_key) + sorted(avoided, key=sort_key)


def mirror_select(candidates: list[dict], history: list[dict], prefs: dict, day_key: str, avoid_keys: set[str] | None = None) -> list[dict]:
    avoid_keys = avoid_keys or set()
    blocked_artists = {a.strip().lower() for a in prefs.get("blockedArtists", set())}
    blocked_styles = set(prefs.get("blockedStyles", set()))
    blocked_tracks = set(prefs.get("blockedTracks", set()))
    liked_styles = set(prefs.get("likedStyles", set()))
    artist_plays: dict[str, int] = {}
    for item in history:
        key = item["artist"].strip().lower()
        if key and key not in ("未知歌手", "未知艺术家"):
            artist_plays[key] = artist_plays.get(key, 0) + max(1, item.get("playCount", 1))
    top_artists = {k for k, count in sorted(artist_plays.items(), key=lambda kv: (-kv[1], kv[0])) if count >= 2}
    top_artists = set(sorted(top_artists, key=lambda k: (-artist_plays[k], k))[:5])
    listened = {f"{h['title'].strip().lower()}|{h['artist'].strip().lower()}" for h in history}
    recent = max(history, key=lambda h: h.get("playedAt", 0)) if history else None
    scene = period_for_hour((recent or {}).get("hour", 12)) if history else "日常"
    scored = []
    for c in candidates:
        if not (c.get("uri") or c.get("onlineSong")):
            continue
        if c["artist"].strip().lower() in blocked_artists:
            continue
        if c["key"] in blocked_tracks:
            continue
        if c.get("style") in blocked_styles:
            continue
        artist_norm = c["artist"].strip().lower()
        song_norm = f"{c['title'].strip().lower()}|{artist_norm}"
        explored = song_norm not in listened and artist_norm not in top_artists and c.get("playCount", 0) == 0
        fresh = bool(c.get("dateAddedMs", 0)) and c.get("fresh", False)
        liked = c.get("style") in liked_styles
        if explored:
            score = 100 + (45 if liked else 0) + (25 if fresh else 0) + (5 if c.get("isFavorite") else 0)
            if liked:
                reason = f"探索 {c.get('style')}"
            elif fresh:
                reason = "新歌推荐"
            elif c.get("style"):
                reason = f"探索 {c['style']}"
            else:
                reason = "探索新歌手"
        else:
            score = 50
            if artist_norm in top_artists:
                score += 120 + min(artist_plays.get(artist_norm, 0), 10) * 12
            if c.get("isFavorite"):
                score += 80
            if liked:
                score += 65
            if c.get("playCount", 0) > 0:
                score += 25 + min(c["playCount"], 10) * 5
            if recent and artist_norm == recent["artist"].strip().lower():
                score += 35
            if fresh:
                score += 15
            if c.get("source") == "HISTORY":
                score += 5
            if artist_norm in top_artists:
                reason = f"常听歌手 {c['artist']}"
            elif c.get("isFavorite"):
                reason = "重温收藏"
            elif liked:
                reason = f"偏好风格 {c.get('style')}"
            elif c.get("playCount", 0) >= 3:
                reason = "热门推荐"
            elif fresh:
                reason = "新歌推荐"
            elif recent and recent.get("title") and artist_norm == recent["artist"].strip().lower():
                reason = f"与《{recent['title']}》相似"
            elif scene != "日常":
                reason = f"适合{scene}"
            else:
                reason = "重温收藏"
        scored.append({"key": c["key"], "score": score, "reason": reason, "explore": explored})
    explore_pool = order_pool([x for x in scored if x["explore"]], day_key, prefs.get("refreshSalt", 0), avoid_keys)
    main_pool = order_pool([x for x in scored if not x["explore"]], day_key, prefs.get("refreshSalt", 0), avoid_keys)
    target = prefs.get("count", 20)
    explore_target = (target * prefs.get("explorePercent", 20)) // 100
    main_target = max(0, target - explore_target)
    picked = main_pool[:main_target] + explore_pool[:explore_target]
    if len(picked) < target:
        used = {x["key"] for x in picked}
        rest = [x for x in (main_pool[main_target:] + explore_pool[explore_target:]) if x["key"] not in used]
        rest = sorted(rest, key=lambda x: (-x["score"], stable_hash(f"{day_key}|{prefs.get('refreshSalt', 0)}|{x['key']}"), x["key"]))
        picked += rest[: target - len(picked)]
    seen = set()
    result = []
    for x in picked:
        if x["key"] in seen:
            continue
        seen.add(x["key"])
        result.append(x)
    return result


# ---------- 1. 文件存在与长程状态 ----------

picks_kt = MEDIA / "MusicDailyPicks.kt"
screen_kt = MEDIA / "MusicDailyScreen.kt"
test_kt = ROOT / "tools/test_round316_music_daily_picks.py"
changelog = ROOT / "CHANGELOG_v2.6_R86.md"
report = ROOT / "reports/ROUND316_R86_VOYAGE_MUSIC_DAILY_PICKS_20261225.md"
exp = Path("/home/user/.doubao/agent_mode/workspace/experience/qingfeng-toolbox-r86-music-daily-picks.md")

for path in [picks_kt, screen_kt, changelog, report, exp]:
    check(path.exists(), f"missing file: {path}")

picks = read(picks_kt) if picks_kt.exists() else ""
screen = read(screen_kt) if screen_kt.exists() else ""

# ---------- 2. 核心不联网 / 数据模型 / 偏好 / 算法 ----------

for needle in [
    "object MusicDailyStore",
    'const val PREFS = "music_daily_picks_v1"',
    "data class DailyPreferences(",
    "val count: Int = 20",
    "val explorePercent: Int = 20",
    "val DAILY_STYLES: List<String>",
    "val DAILY_COUNTS: List<Int> = listOf(10, 20, 30)",
    "val DAILY_EXPLORE_OPTIONS: List<Int> = listOf(0, 20, 40)",
    "fun DailyPreferences.sanitized()",
    "fun buildDailyCandidates(",
    "fun buildDailyTaste(",
    "fun generateDailyPicks(",
    "fun inferDailyStyle(",
    "fun dailyPeriodForHour(",
    "fun stableDailyHash(",
    "fun dailyDayKey(",
    "val lastKeys: Set<String>",
    "val lastRecognizedAt: Long",
    "val lastRecognizedCount: Int",
    "blockedArtists = blockedArtists.map { it.trim() }",
    "blockedTracks = blockedTracks.map { it.trim() }",
    "take(80)",
]:
    check(needle in picks, f"MusicDailyPicks missing: {needle}")

for forbidden in ["java.net", "HttpURLConnection", "openConnection", "okhttp", "OkHttpClient", "URL("]:
    check(forbidden not in picks, f"MusicDailyPicks must stay offline, found: {forbidden}")
for forbidden in ["HttpURLConnection", "openConnection", "okhttp"]:
    check(forbidden not in screen, f"MusicDailyScreen must stay offline, found: {forbidden}")

check("runCatching" in picks and "getOrDefault(DailyPreferences())" in picks, "store decode must fall back to defaults on corrupt JSON")
check("it !in rawBlocked" in picks, "sanitize must let blocked style win over liked style")
check("freshCutoff = nowMs - 30L * 86_400_000L" in picks, "fresh window must be 30 days")
check("recentSeed" in picks and "formatDailyReasonSimilar" in picks, "similar reason should use most recent listened song")
check("if (artistNorm in topArtistNorms) computed += 120" in picks, "top artist boost missing")
check("if (candidate.isFavorite) computed += 80" in picks, "favorite boost missing")
check("if (likedStyle) computed += 65" in picks, "liked style boost missing")
check("blockedStyles" in picks and "blockedTracks" in picks and "blockedArtists" in picks, "daily filters missing")
check("avoidKeys" in picks and "lastKeys" in picks, "refresh should avoid previous batch keys")
check("return 0L" not in picks.split("fun stableDailyHash")[1][:500].replace("var hash = 0L", ""), "stableDailyHash should not be empty")

# 文案逐字对照 Voyage 1.1.5
voyage = voyage_strings()
string_map = {
    "music_daily_title": "每日推荐",
    "music_daily_default_headline": "今日推荐",
    "music_daily_default_subtitle": "依据收听偏好挑选",
    "music_daily_enabled_desc": "在首页显示",
    "music_daily_count": "每日数量",
    "music_daily_explore": "探索比例",
    "music_daily_learning": "学习轮次",
    "music_daily_taste": "口味画像",
    "music_daily_taste_empty": "收听记录不足",
    "music_daily_taste_artists": "常听歌手",
    "music_daily_taste_styles": "偏好风格",
    "music_daily_taste_listens": "收听次数",
    "music_daily_taste_time": "收听时长",
    "music_daily_taste_finish": "完播率",
    "music_daily_taste_hours": "收听时段",
    "music_daily_blocked_artists": "不推荐的歌手",
    "music_daily_blocked_none": "暂无",
    "music_daily_clear": "清除听歌记录与学习结果",
    "music_daily_clear_action": "清除",
    "music_daily_clear_confirm": "清除后将重新学习收听偏好。",
    "music_daily_cleared": "已清除听歌记录",
    "music_daily_dislike_track": "不想听这首",
    "music_daily_dislike_artist": "不再推荐该歌手",
    "music_daily_disliked": "已更新推荐偏好",
    "music_daily_refresh": "换一批",
    "music_daily_play": "播放每日推荐",
    "music_daily_empty": "暂无推荐",
    "music_daily_settings": "推荐设置",
    "music_daily_styles": "风格偏好",
    "music_daily_styles_desc": "点按一次喜欢，再点按不推荐",
    "music_daily_style_liked": "喜欢",
    "music_daily_style_blocked": "不推荐",
    "music_daily_platforms": "推荐来源",
    "music_daily_plugin_off": "已停用的插件",
    "music_daily_audio": "风格识别",
    "music_daily_audio_run": "立即识别",
    "music_daily_audio_running": "正在识别",
    "music_daily_audio_done": "识别完成",
    "music_daily_audio_failed": "识别失败",
    "music_daily_audio_none": "没有可识别的新歌曲",
}
for name, value in string_map.items():
    check(voyage.get(name) == value, f"Voyage string mismatch for {name}: {voyage.get(name)!r} != {value!r}")
    check(f'"{value}"' in picks, f"MusicDailyPicks missing literal UI string from Voyage {name}: {value}")

voyage_templates = {
    "music_daily_audio_last": "上次识别 %s",
    "music_daily_reason_artist": "常听歌手 %s",
    "music_daily_reason_explore": "探索 %s",
    "music_daily_reason_explore_plain": "探索新歌手",
    "music_daily_reason_fresh": "新歌推荐",
    "music_daily_reason_hot": "热门推荐",
    "music_daily_reason_rediscover": "重温收藏",
    "music_daily_reason_scene": "适合%s",
    "music_daily_reason_similar": "与《%s》相似",
    "music_daily_reason_style": "偏好风格 %s",
    "music_daily_dislike_style": "不再推荐%s",
    "music_daily_scenes": "场景",
    "music_daily_data": "数据",
}
for name, normalized in voyage_templates.items():
    original = voyage.get(name, "")
    expected = original.replace("%1$s", "%s").replace("%2$s", "%s")
    if name in ("music_daily_reason_explore_plain", "music_daily_reason_fresh", "music_daily_reason_hot", "music_daily_reason_rediscover", "music_daily_scenes", "music_daily_data"):
        check(original == normalized, f"Voyage fixed string mismatch {name}: {original!r} != {normalized!r}")
        check(f'"{normalized}"' in picks, f"missing fixed template literal: {normalized}")
    else:
        check(expected == normalized, f"Voyage template mismatch {name}: {expected!r} != {normalized!r}")
        check(f'"{normalized}"' in picks, f"missing template literal: {normalized}")


def voyage_string(name: str) -> str:
    return voyage.get(name, "")


for pair in [
    ("music_daily_title_one", "%1$s精选", "精选"),
    ("music_daily_title_two", "%1$s与%2$s", "与"),
]:
    check(pair[1] in voyage_string(pair[0]), f"Voyage template changed for {pair[0]}: {voyage_string(pair[0])!r}")
check('"${topArtists[0]}精选"' in picks, "single top artist headline template missing")
check('"${topArtists[0]}与${topArtists[1]}"' in picks, "two top artists headline template missing")
check("${formatDailyHours(hours)} 小时" in picks, "hours value template missing")

# Python 镜像：风格/时段/哈希
style_cases = [
    ("摇滚现场", "", "", "摇滚"),
    ("Folk Night", "", "", "民谣"),
    ("Lo-Fi 钢琴", "", "", "轻音乐"),
    ("Jazz Night", "", "", "爵士"),
    ("K-Pop 流行", "", "", "流行"),
    ("动漫主题曲", "", "", "ACG"),
    ("EP 电子", "", "", "电子"),
    ("说唱现场", "", "", "说唱"),
    ("古典交响", "", "", "古典"),
    ("R&B Soul", "", "", "R&B"),
    ("普通歌曲", "", "", None),
]
for title, artist, album, expected in style_cases:
    check(infer_style(title, artist, album) == expected, f"style mirror failed: {title} -> {infer_style(title, artist, album)}")

period_cases = [(5, "清晨"), (10, "清晨"), (11, "午后"), (16, "午后"), (17, "夜晚"), (22, "夜晚"), (23, "深夜"), (2, "深夜"), (-1, "深夜"), (29, "清晨")]
for hour, expected in period_cases:
    check(period_for_hour(hour) == expected, f"period mirror failed: {hour} -> {period_for_hour(hour)}")
check(stable_hash("20261225|0|local:a") == stable_hash("20261225|0|local:a"), "stable hash must be deterministic")
check(stable_hash("20261225|0|local:a") != stable_hash("20261226|0|local:a"), "stable hash should react to day key")
check(0 <= stable_hash("任何内容") <= 0x7FFFFFFF, "stable hash must be 31-bit")

# Python 镜像：选择算法不变量
candidates = [
    {"key": "local:a", "title": "甲一", "artist": "常听歌手甲", "style": "摇滚", "playCount": 5, "source": "HISTORY", "uri": "content://a"},
    {"key": "local:b", "title": "甲二", "artist": "常听歌手甲", "style": "摇滚", "uri": "content://b", "isFavorite": True},
    {"key": "local:c", "title": "新歌", "artist": "新歌手乙", "style": "流行", "uri": "content://c"},
    {"key": "online:d", "title": "收藏曲", "artist": "收藏歌手丙", "style": "爵士", "onlineSong": {"id": 1}, "isFavorite": True, "source": "FAVORITE"},
    {"key": "history:e", "title": "最近曲", "artist": "最近歌手丁", "style": "民谣", "uri": "https://e", "playCount": 2, "source": "HISTORY"},
    {"key": "local:f", "title": "坏歌手曲", "artist": "坏歌手", "style": "流行", "uri": "content://f"},
    {"key": "local:g", "title": "电子曲", "artist": "电子手", "style": "电子", "uri": "content://g"},
    {"key": "local:h", "title": "又一首", "artist": "新歌手戊", "style": None, "uri": "content://h", "fresh": True, "dateAddedMs": 1},
] + [
    {"key": f"local:j{i}", "title": f"己{i}", "artist": "常听歌手己", "style": None, "uri": f"content://j{i}", "playCount": 2 if i == 1 else 0}
    for i in range(1, 9)
]
hist = [
    {"title": "甲一", "artist": "常听歌手甲", "playCount": 5, "playedAt": 300, "hour": 20, "durationMs": 180000},
    {"title": "最近曲", "artist": "最近歌手丁", "playCount": 2, "playedAt": 500, "hour": 20, "durationMs": 240000},
    {"title": "收藏曲", "artist": "收藏歌手丙", "playCount": 1, "playedAt": 400, "hour": 20, "durationMs": 200000},
    {"title": "己1", "artist": "常听歌手己", "playCount": 2, "playedAt": 350, "hour": 20, "durationMs": 210000},
]
base_prefs = {"count": 10, "explorePercent": 20, "likedStyles": {"民谣", "爵士"}, "blockedStyles": {"电子"}, "blockedArtists": {"坏歌手"}, "blockedTracks": set(), "refreshSalt": 0}
first = mirror_select(candidates, hist, base_prefs, "20261225")
check(len(first) == 10, f"mirror selection should fill 10 picks, got {len(first)}")
check(len({x["key"] for x in first}) == len(first), "mirror selection must dedupe")
check(all(x["key"] not in {"local:f", "local:g"} for x in first), "blocked artist/style leaked into selections")
check(first[0]["key"] in {"local:a", "local:b", "history:e"} and first[0]["reason"].startswith("常听歌手 "), f"top artist song should rank first, got {first[0]}")
explores = [x for x in first if x["explore"]]
check(len(explores) <= 2, f"explore ratio must cap explore picks, got {len(explores)}")
check(first == mirror_select(candidates, hist, base_prefs, "20261225"), "same inputs must be deterministic")
refresh_prefs = dict(base_prefs, refreshSalt=1)
second = mirror_select(candidates, hist, refresh_prefs, "20261225", avoid_keys={x["key"] for x in first})
check([x["key"] for x in second] != [x["key"] for x in first], "refresh with avoid keys should change ordering")
check(any(x["key"] not in {y["key"] for y in first} for x in second), "refresh should surface unselected candidates when pool allows")
blocked_track_prefs = dict(base_prefs, blockedTracks={first[0]["key"]})
third = mirror_select(candidates, hist, blocked_track_prefs, "20261225")
check(all(x["key"] != first[0]["key"] for x in third), "blocked track must disappear")
check(any(x["key"] == "local:a" and x["reason"] == "常听歌手 常听歌手甲" for x in first), "top artist reason should use Voyage template")
check(any(x["key"] == "online:d" and x["reason"] == "重温收藏" for x in first), "favorite rediscover reason should appear")
check("新歌推荐" in {x["reason"] for x in first} and "探索 流行" in {x["reason"] for x in first}, "explore/fresh reasons should appear")

fav_candidates = [{"key": "online:fav", "title": "收藏曲", "artist": "收藏歌手丙", "style": "爵士", "onlineSong": {"id": 1}, "isFavorite": True, "source": "FAVORITE"}]
fav_history = [
    {"title": "收藏曲", "artist": "收藏歌手丙", "playCount": 1, "playedAt": 10, "hour": 12, "durationMs": 1000},
    {"title": "高频曲", "artist": "高频歌手", "playCount": 4, "playedAt": 20, "hour": 12, "durationMs": 1000},
]
fav_picks = mirror_select(fav_candidates, fav_history, {"count": 1, "explorePercent": 0, "blockedStyles": set(), "blockedArtists": set(), "blockedTracks": set(), "refreshSalt": 0}, "20261225")
check(len(fav_picks) == 1 and fav_picks[0]["reason"] == "重温收藏", f"favorite non-top artist reason should be rediscover, got {fav_picks}")

# ---------- 3. 页面契约 ----------

for needle in [
    "fun MusicDailyScreen(",
    "fun MusicDailyHomeBanner(",
    "val permissionLauncher = rememberLauncherForActivityResult",
    "scanAudioLibrary(context)",
    "MusicPlaybackController(context, container.media)",
    "PlayHistory.clear(context)",
    "MusicDailyStore.reset(context, keepEnabled = prefs.enabled)",
    "MusicDailyText.CLEAR_CONFIRM",
    "AlertDialog(",
    "MusicDailyText.PLUGIN_OFF",
    "MusicDailyText.AUDIO_ESTIMATE_NOTE",
    "MusicDailyText.DISLIKE_TRACK",
    "MusicDailyText.DISLIKE_ARTIST",
    "formatDailyDislikeStyle",
    "container.media.setQueue(queue, index)",
    "container.media.play()",
    "playbackController.startSong(",
    "QfTopAppBarBack(",
    "MusicVoyagePrimaryButton(",
    "MusicVoyageEmptyState(",
    "DAILY_COUNTS.forEach",
    "DAILY_EXPLORE_OPTIONS.forEach",
    "DAILY_STYLES.forEach",
    "Switch(",
    "prefs.lastRecognizedAt",
    "prefs.lastRecognizedCount",
    "lastRecognizedCount = recognized",
]:
    check(needle in screen, f"MusicDailyScreen missing: {needle}")

check("import androidx.lifecycle.compose.LocalLifecycleOwner" in screen, "must import lifecycle-compose LocalLifecycleOwner like rest of project")
check("androidx.compose.ui.platform.LocalLifecycleOwner" not in screen, "must not use deprecated Compose UI LocalLifecycleOwner import")
check("import androidx.compose.ui.text.font.FontWeight" in screen, "FontWeight import missing")
check("onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }" in screen, "lifecycle observer must be disposed")
check("permissionLauncher.launch(dailyAudioPermissionName())" in screen, "permission request callback missing")
check("enable = " not in screen and "enabled = " in screen, "sanity")
check("AUDIO_ESTIMATE_NOTE" in screen and "不做音频声学识别" in picks, "style recognition must disclose non-acoustic heuristic")
check("完播率" in picks and "暂未记录" in picks, "completion rate must be honestly marked unavailable")
check("本地曲库" in screen and "收藏" in screen and "最近播放" in screen and "在线插件" in screen, "sources rows missing")
check("${MusicDailyText.PLUGIN_OFF}（本期仅使用本地曲库、收藏与最近播放）" in screen, "plugin source must be marked disabled")
check("MusicDailyHomeBanner" in screen and "enabled = MusicDailyStore.load(context).enabled" in screen, "home banner must respect enabled switch")
check("removeBlockedArtist" in screen and "blockedArtists = prefs.blockedArtists - name" in screen, "blocked artist removal missing")

# ---------- 4. 路由/入口/版本/公告/文档 ----------

routes = read(ROUTES)
check('const val MUSIC_DAILY = "music_daily"' in routes, "QfRoutes.MUSIC_DAILY missing")
main = read(MAIN)
check("composable(QfRoutes.MUSIC_DAILY)" in main, "MainScreen missing MUSIC_DAILY composable")
daily_route_idx = main.find("composable(QfRoutes.MUSIC_DAILY)")
daily_block = main[daily_route_idx:daily_route_idx + 360]
check("musicColorScheme(LocalThemeDark.current)" in daily_block, "MUSIC_DAILY should use music color scheme")
check("com.toolbox.allinone.media.MusicDailyScreen(navController, appContainer)" in daily_block, "MUSIC_DAILY must open MusicDailyScreen")
check("MUSIC_DAILY" not in read(TOOLS), "tools center must stay at 125 items (no new tool)")
check(count_tool_items(read(TOOLS)) == 125, f"tool count changed: {count_tool_items(read(TOOLS))}")

mine = read(MEDIA / "MusicMineScreen.kt")
check('MusicVoyageEntry("每日推荐"' in mine and "QfRoutes.MUSIC_DAILY" in mine, "Mine entry missing daily picks")
check("Icons.Default.AutoAwesome" in mine, "Mine entry icon missing")
discover = read(MEDIA / "MusicDiscoverScreen.kt")
check("MusicDailyHomeBanner(" in discover and "QfRoutes.MUSIC_DAILY" in discover, "Discover banner/route missing")
check(discover.find("MusicDailyHomeBanner(") < discover.find("dailyRecommendation?.let { daily ->"), "Discover banner should sit before online daily shelf")

build = read(ROOT / "app/build.gradle.kts")
check('versionCode = 26' in build and 'versionName = "2.6"' in build, "version must stay 2.6 / 26")
app_version = read(APP_VERSION)
check("const val NAME = \"2.6\"" in app_version and "const val CODE = 26" in app_version, "AppVersion must stay 2.6 / 26")
r86_id = 'id = "v2_6_music_daily_picks_r86_2026_12_25"'
r85_id = 'id = "v2_6_radio_voyage_r85_2026_12_24"'
check(r86_id in app_version and r85_id in app_version, "R86/R85 announcement ids missing")
check(app_version.find(r86_id) < app_version.find(r85_id), "R86 announcement must be above R85")
check("2.6 增强：音乐每日推荐（本地口味画像）" in app_version, "R86 announcement title missing")
check("ANNOUNCEMENT_BODY_2026_12_25_R86" in app_version and "CHANGELOG_v2.6_R86.md" in app_version, "R86 announcement body missing")
check("未新增工具（工具中心仍 125 项）" in app_version, "R86 announcement should state tool count unchanged")

open_source = read(OPEN_SOURCE)
check("R86 Voyage 1.1.5 音乐每日推荐" in open_source and "R85 Voyage 1.1.5 电台 + 电台悬浮球" in open_source, "OpenSource R86/R85 groups missing")
check(open_source.find("R86 Voyage 1.1.5 音乐每日推荐") < open_source.find("R85 Voyage 1.1.5 电台 + 电台悬浮球"), "OpenSource R86 must be above R85")
check("music_daily_*" in open_source and "不联网" in open_source, "OpenSource R86 description missing key bounds")

readme = read(README)
check(
    # R121 起轮次进到三位数：原正则 R(8[6-9]|9\d+) 只能匹配 R86–R99+，加 R1\d{2,} 分支
    re.search(r"当前版本（v2\.6 / versionCode 26，R(8[6-9]|9\d+|1\d{2,}) 持续增强）", readme) is not None,
    "README version header should stay v2.6/26 and be at least R86",
)
check(readme.find("R86 增强（Voyage 1.1.5 音乐每日推荐）") < readme.find("R85 增强（Voyage 1.1.5 电台 + 电台悬浮球）"), "README R86 must be above R85")
check("CHANGELOG_v2.6_R86.md" in readme and "reports/ROUND316_R86_VOYAGE_MUSIC_DAILY_PICKS_20261225.md" in readme, "README R86 doc links missing")

manifest = read(ROOT / "app/src/main/AndroidManifest.xml")
check("android.permission.READ_MEDIA_AUDIO" in manifest, "existing READ_MEDIA_AUDIO permission should be present")
check("SYSTEM_ALERT_WINDOW" not in manifest, "daily picks must not add overlay permission")
check("READ_MEDIA_AUDIO" in (picks + screen), "audio permission reference missing")
check("READ_EXTERNAL_STORAGE" in screen, "legacy audio permission fallback missing")
gradle = read(ROOT / "app/build.gradle.kts")
check("music_daily" not in gradle and "music-daily" not in gradle, "daily picks must not add Gradle dependencies")

# 文档/经验关键声明
if changelog.exists():
    cl = read(changelog)
    for needle in ["R86", "每日推荐", "音乐每日推荐", "未运行 Gradle", "未编译", "music_daily", "已停用的插件", "不做音频声学识别"]:
        check(needle in cl, f"CHANGELOG R86 missing: {needle}")
if report.exists():
    rp = read(report)
    for needle in ["ROUND316", "R86", "MusicDailyPicks.kt", "MusicDailyScreen.kt", "test_round316_music_daily_picks.py", "未运行 Gradle", "未使用平台浏览器", "限制"]:
        check(needle in rp, f"ROUND316 report missing: {needle}")
if exp.exists():
    ex = read(exp)
    for needle in ["R86", "MusicDailyPicks.kt", "MusicDailyScreen.kt", "踩坑记录", "未编译"]:
        check(needle in ex, f"R86 experience missing: {needle}")

# ---------- 5. 词法括号配平 ----------

for path in [picks_kt, screen_kt, ROUTES, MAIN, MEDIA / "MusicMineScreen.kt", MEDIA / "MusicDiscoverScreen.kt", APP_VERSION, OPEN_SOURCE]:
    if path.exists():
        check(brackets_balanced(read(path)), f"brackets not balanced: {path.relative_to(ROOT)}")

# ---------- 6. 长程图谱/门禁（节点文件） ----------

graph = ROOT / ".long-horizon/brain/graph-index.json"
loop = ROOT / ".long-horizon/loop-state.json"
for path in [graph, loop]:
    check(path.exists(), f"missing long-horizon file: {path}")
for node in [
    ".long-horizon/brain/tasks/task-20261225-r86daily.md",
    ".long-horizon/brain/decisions/decision-20261225-e86a01.md",
    ".long-horizon/brain/patterns/pattern-20261225-g86c03.md",
    ".long-horizon/brain/milestones/milestone-20261225-h86d04.md",
]:
    check((ROOT / node).exists(), f"missing R86 brain node: {node}")

if errors:
    print(f"R86 music daily picks: {len(errors)} check(s) failed", file=sys.stderr)
    for err in errors:
        print(f"  - {err}", file=sys.stderr)
    sys.exit(1)
print("R86 music daily picks: all static contracts and mirrored pure-function checks passed")