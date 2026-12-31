#!/usr/bin/env python3
"""R88 静态契约：听歌报告（周/月/年 + 本地分享图）+ Room 会话只读查询 + 页面/路由/文档/长程节点。

不运行 Gradle、不使用平台浏览器；只做源码/文案/字面量与 Python 镜像纯函数核对。
"""
from pathlib import Path
from datetime import datetime, timedelta, timezone
import json
import re
import sys

ROOT = Path(__file__).resolve().parent.parent
JAVA = ROOT / "app/src/main/java/com/toolbox/allinone"
MEDIA = JAVA / "media"
REPORT_MODEL = MEDIA / "MusicReport.kt"
REPORT_IMAGE = MEDIA / "MusicReportImage.kt"
REPORT_SCREEN = MEDIA / "MusicReportScreen.kt"
MINE_SCREEN = MEDIA / "MusicMineScreen.kt"
MAIN_SCREEN = JAVA / "ui/MainScreen.kt"
ROUTES = JAVA / "ui/QfRoutes.kt"
DOMAIN = JAVA / "domain/MediaRepository.kt"
USAGE_DAO = JAVA / "data/db/PreviewUsageDao.kt"
USAGE_REPO = JAVA / "data/repository/PreviewUsageRepository.kt"
USAGE_ENTITY = JAVA / "data/db/PreviewUsageEntity.kt"
APP_DB = JAVA / "data/db/AppDatabase.kt"
APP_VERSION = JAVA / "core/AppVersion.kt"
OPEN_SOURCE = JAVA / "ui/screens/OpenSourceScreen.kt"
TOOLS = JAVA / "ui/screens/ToolsScreen.kt"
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


# ---------- Python 镜像：听歌报告周期与聚合 ----------

TZ = timezone(timedelta(hours=8))
MIN_OFFSET = -600
MAX_OFFSET = 0
HOUR_LABELS = ["0-4时", "4-8时", "8-12时", "12-16时", "16-20时", "20-24时"]
WEEKDAY_LABELS = ["一", "二", "三", "四", "五", "六", "日"]


def clamp_offset(offset: int) -> int:
    return max(MIN_OFFSET, min(MAX_OFFSET, offset))


def local_dt(ms: int) -> datetime:
    return datetime.fromtimestamp(ms / 1000, TZ)


def make_ms(year: int, month: int, day: int, hour: int = 0, minute: int = 0) -> int:
    return int(datetime(year, month, day, hour, minute, tzinfo=TZ).timestamp() * 1000)


def range_for(period: str, anchor_ms: int, offset: int) -> tuple[int, int, str, int]:
    safe = clamp_offset(offset)
    anchor = local_dt(anchor_ms).date()
    if period == "WEEK":
        start = anchor - timedelta(days=anchor.weekday()) + timedelta(weeks=safe)
        end_excl = start + timedelta(days=7)
        end = start + timedelta(days=6)
        if start.year == end.year:
            label = f"{start.year}年{start.month}月{start.day}日 - {end.month}月{end.day}日"
        else:
            label = f"{start.year}年{start.month}月{start.day}日 - {end.year}年{end.month}月{end.day}日"
    elif period == "MONTH":
        start = anchor.replace(day=1) + timedelta(days=0)
        # month arithmetic without dateutil
        total = (anchor.year * 12 + (anchor.month - 1)) + safe
        year, month0 = divmod(total, 12)
        start = start.replace(year=year, month=month0 + 1, day=1)
        if month0 == 11:
            end_excl = start.replace(year=year + 1, month=1, day=1)
        else:
            end_excl = start.replace(month=month0 + 2, day=1)
        label = f"{start.year}年{start.month}月"
    else:
        year0 = anchor.year + safe
        start = datetime(year0, 1, 1, tzinfo=TZ).date()
        end_excl = datetime(year0 + 1, 1, 1, tzinfo=TZ).date()
        label = f"{year0}年"
    start_ms = int(datetime(start.year, start.month, start.day, tzinfo=TZ).timestamp() * 1000)
    end_ms = int(datetime(end_excl.year, end_excl.month, end_excl.day, tzinfo=TZ).timestamp() * 1000)
    return start_ms, end_ms, label, safe


def minutes_ceil(ms: int) -> int:
    return 0 if ms <= 0 else (ms + 59_999) // 60_000


def format_duration(ms: int) -> str:
    if ms <= 0:
        return "0 分钟"
    minutes = minutes_ceil(ms)
    if minutes >= 60:
        return f"{minutes // 60} 小时 {minutes % 60} 分钟"
    return f"{minutes} 分钟"


def track_key(session: dict) -> str:
    if session["uri"].strip():
        return "uri:" + session["uri"]
    return "song:" + session["title"].strip().lower() + "|" + session["artist"].strip().lower()


def build_report(period: str, anchor_ms: int, offset: int, sessions: list[dict]) -> dict:
    start_ms, end_ms, label, safe = range_for(period, anchor_ms, offset)
    p_start, p_end, p_label, _ = range_for(period, anchor_ms, safe - 1)
    ordered = sorted(sessions, key=lambda s: (s["startedAt"], s["endedAt"]))
    in_range = [s for s in ordered if start_ms <= s["startedAt"] < end_ms]
    previous = [s for s in ordered if p_start <= s["startedAt"] < p_end]
    total_ms = sum(max(0, s["durationMs"]) for s in in_range)
    grouped: dict[str, list[dict]] = {}
    for s in in_range:
        grouped.setdefault(track_key(s), []).append(s)
    track_ranks = []
    for key, items in grouped.items():
        first = min(items, key=lambda s: s["startedAt"])
        track_ranks.append({
            "key": key,
            "name": first["title"].strip() or "未知歌曲",
            "subtitle": first["artist"].strip() or "未知歌手",
            "plays": len(items),
            "durationMs": sum(max(0, s["durationMs"]) for s in items),
        })
    track_ranks.sort(key=lambda r: (-r["plays"], -r["durationMs"], r["name"]))
    artist_items = [s for s in in_range if s["artist"].strip()]
    artist_groups: dict[str, list[dict]] = {}
    for s in artist_items:
        artist_groups.setdefault(s["artist"].strip().lower(), []).append(s)
    artist_ranks = []
    for key, items in artist_groups.items():
        artist_ranks.append({
            "key": key,
            "name": items[0]["artist"].strip(),
            "subtitle": f"{len({track_key(x) for x in items})} 首歌曲",
            "plays": len(items),
            "durationMs": sum(max(0, s["durationMs"]) for s in items),
        })
    artist_ranks.sort(key=lambda r: (-r["plays"], -r["durationMs"], r["name"]))

    days: dict = {}
    for s in in_range:
        d = local_dt(s["startedAt"]).date()
        days.setdefault(d, []).append(s)
    peak_day = None
    if days:
        day_rows = [{
            "date": d,
            "label": f"{d.month}月{d.day}日",
            "plays": len(items),
            "durationMs": sum(max(0, s["durationMs"]) for s in items),
        } for d, items in days.items()]
        day_rows.sort(key=lambda r: (-r["durationMs"], -r["plays"], r["date"].isoformat()))
        peak_day = day_rows[0]

    latest_minutes = None
    for s in in_range:
        dt = local_dt(s["startedAt"])
        minute = dt.hour * 60 + dt.minute
        if latest_minutes is None or minute > latest_minutes:
            latest_minutes = minute
    latest_text = "--:--" if latest_minutes is None else f"{latest_minutes // 60:02d}:{latest_minutes % 60:02d}"
    first_session = min(in_range, key=lambda s: s["startedAt"]) if in_range else None
    first_track = None
    if first_session is not None:
        key = track_key(first_session)
        first_track = {
            "key": key,
            "name": first_session["title"].strip() or "未知歌曲",
            "subtitle": first_session["artist"].strip() or "未知歌手",
            "plays": len(grouped.get(key, [])),
            "durationMs": max(0, first_session["durationMs"]),
        }
    most_repeated = track_ranks[0] if track_ranks else None
    repeat_text = "--" if most_repeated is None else f"《{most_repeated['name']}》 {most_repeated['plays']} 次"

    up_to_end = [s for s in ordered if s["startedAt"] < end_ms]
    track_first: dict[str, int] = {}
    artist_first: dict[str, int] = {}
    artist_display: dict[str, str] = {}
    for s in up_to_end:
        key = track_key(s)
        if key not in track_first or s["startedAt"] < track_first[key]:
            track_first[key] = s["startedAt"]
        akey = s["artist"].strip().lower()
        if akey:
            if akey not in artist_first or s["startedAt"] < artist_first[akey]:
                artist_first[akey] = s["startedAt"]
            artist_display.setdefault(akey, s["artist"].strip())
    new_tracks = sum(1 for t in track_first.values() if start_ms <= t < end_ms)
    new_artist_pairs = sorted(
        [(t, k) for k, t in artist_first.items() if start_ms <= t < end_ms],
        key=lambda x: (x[0], x[1]),
    )
    new_artists = [artist_display[k] for _, k in new_artist_pairs]
    discoveries = new_artists[:12]

    def buckets(count: int, index_of, label_of) -> list[dict]:
        durations = [0] * count
        plays = [0] * count
        for s in in_range:
            idx = max(0, min(count - 1, index_of(s)))
            durations[idx] += max(0, s["durationMs"])
            plays[idx] += 1
        return [{
            "label": label_of(i),
            "plays": plays[i],
            "durationMs": durations[i],
            "ratio": (durations[i] / total_ms) if total_ms > 0 else 0.0,
        } for i in range(count)]

    hour_buckets = buckets(6, lambda s: local_dt(s["startedAt"]).hour // 4, lambda i: HOUR_LABELS[i])
    weekday_buckets = buckets(7, lambda s: local_dt(s["startedAt"]).weekday(), lambda i: WEEKDAY_LABELS[i])
    month_buckets = buckets(12, lambda s: local_dt(s["startedAt"]).month - 1, lambda i: f"{i + 1}月")

    previous_plays = len(previous)
    delta = len(in_range) - previous_plays
    if delta > 0:
        change_kind, change_text = "up", f"比上期多 {delta} 次"
    elif delta < 0:
        change_kind, change_text = "down", f"比上期少 {abs(delta)} 次"
    else:
        change_kind, change_text = "flat", "与上期持平"

    return {
        "startMs": start_ms,
        "endMs": end_ms,
        "label": label,
        "previousLabel": p_label,
        "hasData": bool(in_range),
        "plays": len(in_range),
        "previousPlays": previous_plays,
        "totalDurationMs": total_ms,
        "minutes": minutes_ceil(total_ms),
        "activeDays": len(days),
        "trackCount": len(grouped),
        "artistCount": len(artist_ranks),
        "newTrackCount": new_tracks,
        "newArtistCount": len(new_artists),
        "discoveries": discoveries,
        "topTracks": track_ranks[:5],
        "topArtists": artist_ranks[:5],
        "firstTrack": first_track,
        "peakDay": peak_day,
        "latestNightText": latest_text,
        "mostRepeated": most_repeated,
        "repeatText": repeat_text,
        "hourBuckets": hour_buckets,
        "weekdayBuckets": weekday_buckets,
        "monthBuckets": month_buckets,
        "changeKind": change_kind,
        "changeText": change_text,
    }


# ---------- 1. Voyage 文案与本地常量 ----------

zh = voyage_strings()
expected_report_keys = sorted(k for k in zh if k.startswith("music_report_"))
check(len(expected_report_keys) == 33, f"expected 33 music_report_* keys, got {len(expected_report_keys)}")
for key in expected_report_keys:
    check(bool(zh.get(key)), f"missing Voyage zh string: {key}")

report_code = read(REPORT_MODEL)
report_src = report_code
report_src_plain = report_src.replace("\\$", "$")  # Kotlin 字符串里 "%1\$s" 的求值结果就是 "%1$s"
for key in expected_report_keys:
    if key in ("music_report_share_footer", "music_report_signed_out"):
        continue
    value = zh[key]
    check(f'"{value}"' in report_src_plain, f"MusicReportText missing literal for {key}: {value}")
check(zh["music_report_share_footer"] == "Voyage 音乐", "Voyage share footer baseline changed")
check(zh["music_report_signed_out"] == "登录后查看听歌报告", "Voyage signed_out baseline changed")
check('const val SHARE_FOOTER = "清风工具箱 · 听歌报告"' in report_src, "share footer must use local Qingfeng brand")
check('const val SIGNED_OUT_LOCAL_NOTE = "本机播放会话 · 无需登录"' in report_src, "local-only note missing")
check("登录后查看听歌报告" not in report_src, "must not gate report behind login")
check("Voyage" not in report_src and "Voyage" not in read(REPORT_IMAGE), "new model/image source must not mention reference brand")
for banned in ["Voyage 音乐", "Voyage音乐", "登录后查看听歌报告", "彩云", "Open-Meteo", "国家预警中心", "MeloX", "Moodist"]:
    for path in [REPORT_MODEL, REPORT_IMAGE, REPORT_SCREEN]:
        check(banned not in read(path), f"{path.name} must not contain reference brand/login text: {banned}")

# ---------- 2. 音乐报告模型静态契约 ----------

for token in [
    "enum class MusicReportPeriod",
    'WEEK("周", "周度")',
    'MONTH("月", "月度")',
    'YEAR("年", "年度")',
    "data class MusicReportSession",
    "data class MusicReportRange",
    "data class MusicReportRank",
    "data class MusicReportBucket",
    "data class MusicReportDay",
    "data class MusicReport(",
    "object MusicReportRanges",
    "MIN_OFFSET = -600",
    "MAX_OFFSET = 0",
    "fun clampOffset(",
    "fun rangeFor(",
    "TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)",
    "object MusicReportBuilder",
    "MAX_TOP_ITEMS = 5",
    "MAX_DISCOVERY_ITEMS = 12",
    "fun build(",
    "fun minutesCeil(",
    "fun formatDuration(",
    "fun trackKey(",
    "buildBuckets(",
    'HOUR_LABELS = listOf("0-4时", "4-8时", "8-12时", "12-16时", "16-20时", "20-24时")',
    'WEEKDAY_LABELS = listOf("一", "二", "三", "四", "五", "六", "日")',
    "latestNightText",
    "repeatText",
]:
    check(token in report_src, f"MusicReport.kt missing token: {token}")
for banned in ["java.net", "HttpURLConnection", "okhttp", "URL(", "http://", "https://", "Retrofit"]:
    check(banned not in strip_kotlin_strings_and_comments(report_src) and banned not in report_src, f"MusicReport must stay offline: {banned}")
check("if (period == MusicReportPeriod.WEEK)" not in report_src, "unexpected week branch")
check(re.search(r"String\.format\(\s*Locale\.ROOT,\s*MusicReportText\.REPEAT_VALUE", report_src) is not None, "repeat value must use Voyage template")
check('String.format(Locale.ROOT, MusicReportText.CHANGE_UP' in report_src, "change_up must use template")
check('String.format(Locale.ROOT, MusicReportText.CHANGE_DOWN' in report_src, "change_down must use template")
check("String.format(Locale.ROOT, \"%02d:%02d\"" in report_src, "latest night format missing")

# Python 镜像：周期边界与跨年
anchor = make_ms(2026, 12, 25, 12, 0)
start, end, label, _ = range_for("WEEK", anchor, 0)
check(local_dt(start).isoformat() == "2026-12-21T00:00:00+08:00", "week start must be Monday")
check(local_dt(end).isoformat() == "2026-12-28T00:00:00+08:00", "week end exclusive must be next Monday")
check(label == "2026年12月21日 - 12月27日", f"week label mismatch: {label}")
_, _, prev_label, _ = range_for("WEEK", anchor, -1)
check(prev_label == "2026年12月14日 - 12月20日", f"previous week label mismatch: {prev_label}")
_, _, month_label, _ = range_for("MONTH", anchor, 0)
check(month_label == "2026年12月", f"month label mismatch: {month_label}")
m_start, m_end, _, _ = range_for("MONTH", anchor, 0)
check(local_dt(m_start).isoformat() == "2026-12-01T00:00:00+08:00", "month start mismatch")
check(local_dt(m_end).isoformat() == "2027-01-01T00:00:00+08:00", "month end exclusive mismatch")
_, _, year_label, _ = range_for("YEAR", anchor, 0)
check(year_label == "2026年", f"year label mismatch: {year_label}")
new_year_anchor = make_ms(2026, 1, 1, 9, 0)
_, _, cross_label, _ = range_for("WEEK", new_year_anchor, 0)
check(cross_label == "2025年12月29日 - 2026年1月4日", f"cross-year week label mismatch: {cross_label}")
check(clamp_offset(-999) == -600 and clamp_offset(5) == 0 and clamp_offset(-2) == -2, "offset clamp mismatch")

# Python 镜像：示例周期聚合
sessions = [
    {"uri": "u1", "title": "晚风", "artist": "林一", "durationMs": 3_600_000, "startedAt": make_ms(2026, 12, 21, 9, 0), "endedAt": make_ms(2026, 12, 21, 10, 0)},
    {"uri": "u2", "title": "星河", "artist": "陈二", "durationMs": 1_800_000, "startedAt": make_ms(2026, 12, 21, 23, 40), "endedAt": make_ms(2026, 12, 22, 0, 10)},
    {"uri": "u1", "title": "晚风", "artist": "林一", "durationMs": 2_400_000, "startedAt": make_ms(2026, 12, 23, 9, 30), "endedAt": make_ms(2026, 12, 23, 10, 10)},
    {"uri": "u3", "title": "旧歌", "artist": "老歌手", "durationMs": 5_400_000, "startedAt": make_ms(2026, 12, 15, 10, 0), "endedAt": make_ms(2026, 12, 15, 11, 30)},
    {"uri": "u1", "title": "晚风", "artist": "林一", "durationMs": 1_200_000, "startedAt": make_ms(2026, 12, 10, 10, 0), "endedAt": make_ms(2026, 12, 10, 10, 20)},
]
rep = build_report("WEEK", anchor, 0, sessions)
check(rep["hasData"] is True, "sample report should have data")
check(rep["plays"] == 3 and rep["previousPlays"] == 1, "plays/previous mismatch")
check(rep["totalDurationMs"] == 7_800_000 and rep["minutes"] == 130, "duration/minutes mismatch")
check(rep["activeDays"] == 2, "active days mismatch")
check(rep["trackCount"] == 2 and rep["artistCount"] == 2, "track/artist count mismatch")
check(rep["newTrackCount"] == 1 and rep["newArtistCount"] == 1, "new counts mismatch")
check(rep["discoveries"] == ["陈二"], f"discoveries mismatch: {rep['discoveries']}")
check([r["name"] for r in rep["topTracks"]] == ["晚风", "星河"], "top tracks order mismatch")
check([r["plays"] for r in rep["topTracks"]] == [2, 1], "top tracks plays mismatch")
check([r["name"] for r in rep["topArtists"]] == ["林一", "陈二"], "top artists order mismatch")
check(rep["firstTrack"]["name"] == "晚风" and rep["firstTrack"]["subtitle"] == "林一", "first track mismatch")
check(rep["peakDay"]["label"] == "12月21日" and rep["peakDay"]["plays"] == 2, "peak day mismatch")
check(rep["latestNightText"] == "23:40", "latest night mismatch")
check(rep["repeatText"] == "《晚风》 2 次", "repeat text mismatch")
check(rep["changeKind"] == "up" and rep["changeText"] == "比上期多 2 次", "change up mismatch")
check(len(rep["hourBuckets"]) == 6 and len(rep["weekdayBuckets"]) == 7 and len(rep["monthBuckets"]) == 12, "bucket counts mismatch")
check(rep["hourBuckets"][2]["plays"] == 2 and rep["hourBuckets"][2]["durationMs"] == 6_000_000, "hour bucket 2 mismatch")
check(rep["hourBuckets"][5]["plays"] == 1 and rep["hourBuckets"][5]["durationMs"] == 1_800_000, "hour bucket 5 mismatch")
check(rep["weekdayBuckets"][0]["plays"] == 2 and rep["weekdayBuckets"][2]["plays"] == 1, "weekday buckets mismatch")
check(rep["monthBuckets"][11]["durationMs"] == 7_800_000, "month bucket Dec mismatch")
check(abs(sum(b["ratio"] for b in rep["hourBuckets"]) - 1.0) < 1e-6, "hour ratios should sum to 1")
check(abs(sum(b["ratio"] for b in rep["weekdayBuckets"]) - 1.0) < 1e-6, "weekday ratios should sum to 1")

# 没有上期 → up；多过当前 → down；相同 → flat
empty_rep = build_report("WEEK", anchor, -10, [])
check(empty_rep["hasData"] is False and empty_rep["plays"] == 0 and empty_rep["minutes"] == 0, "empty report mismatch")
check(empty_rep["latestNightText"] == "--:--" and empty_rep["repeatText"] == "--", "empty placeholders mismatch")
check(empty_rep["changeKind"] == "flat" and empty_rep["changeText"] == "与上期持平", "empty change mismatch")
check(all(b["ratio"] == 0.0 for b in empty_rep["hourBuckets"]), "empty bucket ratios must be 0")
flat_sessions = [
    {"uri": "a", "title": "A", "artist": "甲", "durationMs": 60_000, "startedAt": make_ms(2026, 12, 22, 10, 0), "endedAt": make_ms(2026, 12, 22, 10, 1)},
    {"uri": "b", "title": "B", "artist": "乙", "durationMs": 60_000, "startedAt": make_ms(2026, 12, 15, 10, 0), "endedAt": make_ms(2026, 12, 15, 10, 1)},
]
flat_rep = build_report("WEEK", anchor, 0, flat_sessions)
check(flat_rep["changeKind"] == "flat" and flat_rep["changeText"] == "与上期持平", "flat change mismatch")
down_sessions = flat_sessions + [
    {"uri": "b", "title": "B", "artist": "乙", "durationMs": 60_000, "startedAt": make_ms(2026, 12, 16, 10, 0), "endedAt": make_ms(2026, 12, 16, 10, 1)},
    {"uri": "c", "title": "C", "artist": "丙", "durationMs": 60_000, "startedAt": make_ms(2026, 12, 17, 10, 0), "endedAt": make_ms(2026, 12, 17, 10, 1)},
]
down_rep = build_report("WEEK", anchor, 0, down_sessions)
check(down_rep["plays"] == 1 and down_rep["previousPlays"] == 3, "down fixture mismatch")
check(down_rep["changeKind"] == "down" and down_rep["changeText"] == "比上期少 2 次", "change down mismatch")

# 无歌手/无标题回退与 trackKey
check(track_key({"uri": "", "title": " Song ", "artist": " Artist "}) == "song:song|artist", "track fallback key mismatch")
check(track_key({"uri": "content://x", "title": "Song", "artist": "Artist"}) == "uri:content://x", "uri key mismatch")
check(minutes_ceil(0) == 0 and minutes_ceil(1) == 1 and minutes_ceil(60_000) == 1 and minutes_ceil(60_001) == 2, "minutes ceil mismatch")
check(format_duration(0) == "0 分钟" and format_duration(30_000) == "1 分钟", "short duration format mismatch")
check(format_duration(3_600_000) == "1 小时 0 分钟" and format_duration(5_400_000) == "1 小时 30 分钟", "hour duration format mismatch")

# ---------- 3. Room 只读会话与仓储/wiring ----------

dao = read(USAGE_DAO)
check('WHERE usageType = \'media\' AND startedAt BETWEEN :start AND :end ORDER BY startedAt ASC' in dao, "DAO media-only query missing")
check("suspend fun mediaSessionsBetween(start: Long, end: Long): List<PreviewUsageEntity>" in dao, "DAO mediaSessionsBetween missing")
repo = read(USAGE_REPO)
for token in [
    "override suspend fun mediaSessions(start: Long, end: Long): List<MediaPlaybackSession>",
    "if (end < start) return emptyList()",
    "dao.mediaSessionsBetween(start, end).map",
    "MediaPlaybackSession(",
    "fileName = row.fileName",
    "completed = row.completed",
]:
    check(token in repo, f"PreviewUsageRepository missing token: {token}")
domain = read(DOMAIN)
for token in [
    "data class MediaPlaybackSession(",
    "val uri: String",
    "val fileName: String",
    "val durationMs: Long",
    "val startedAt: Long",
    "val endedAt: Long",
    "val completed: Boolean",
    "suspend fun mediaSessions(start: Long, end: Long): List<MediaPlaybackSession> = emptyList()",
]:
    check(token in domain, f"PreviewUsageGateway missing token: {token}")
entity = read(USAGE_ENTITY)
check("usageType" in entity and "startedAt" in entity and "durationMs" in entity, "preview_usage entity columns missing")
check("artist" not in entity.lower(), "must not add artist column to preview_usage schema")
app_db = read(APP_DB)
check("PreviewUsageEntity::class" in app_db and app_db.count("PreviewUsageEntity::class") == 1, "preview_usage entity registration changed")
check("MusicReport" not in app_db, "report must not add new Room entity")

# ---------- 4. 页面接线 / 路由 / 入口 ----------

screen = read(REPORT_SCREEN)
for token in [
    "fun MusicReportScreen(",
    "navController: NavController",
    "container: AppContainer",
    "container.previewUsage.mediaSessions(0L, range.endMs - 1L)",
    "PlayHistory.load(context)",
    "historyByUri[row.uri]",
    "artistByTitle",
    "MusicReportBuilder.build(period, anchorMs, offset, sessions)",
    "MusicReportRanges.clampOffset(offset - 1)",
    "MusicReportRanges.clampOffset(offset + 1)",
    "enabled = offset > MusicReportRanges.MIN_OFFSET",
    "enabled = offset < MusicReportRanges.MAX_OFFSET",
    "period = selected",
    "offset = 0",
    "MusicReportImage.renderToFile(context, target)",
    "MusicReportImage.shareIntent(context, file)",
    "MusicReportText.SHARE_FAILED",
    "MusicReportText.SHARE_READY",
    "MusicReportText.EMPTY",
    "MusicReportText.SHARE_HINT",
    "MusicReportText.PRIVACY_NOTE",
    "MusicReportText.SIGNED_OUT_LOCAL_NOTE",
    "MusicReportText.FIRST_TRACK",
    "MusicReportText.PEAK_DAY",
    "MusicReportText.LATEST_NIGHT",
    "MusicReportText.MOST_REPEATED",
    "MusicReportText.TOP_TRACKS",
    "MusicReportText.TOP_ARTISTS",
    "MusicReportText.DISCOVERIES",
    "MusicReportText.HOURS",
    "MusicReportText.WEEKDAYS",
    "MusicReportText.MONTHS",
    "report.period != MusicReportPeriod.WEEK",
    "report.period == MusicReportPeriod.YEAR",
    "QfTopAppBarBack",
    "MusicVoyageEmptyState",
    "MusicVoyagePrimaryButton",
    "CircularProgressIndicator",
    "if (sharing) return",
]:
    check(token in screen, f"MusicReportScreen missing token: {token}")
check("登录" not in screen.replace("无需登录", ""), "report screen must not contain login flow text")
check("music_report_signed_out" not in screen, "must not reference signed_out key")
check("fun MusicReportScreen(" in screen, "screen function missing")

routes = read(ROUTES)
check('const val MUSIC_REPORT = "music_report"' in routes, "MUSIC_REPORT route missing")
main = read(MAIN_SCREEN)
check("composable(QfRoutes.MUSIC_REPORT)" in main, "MUSIC_REPORT composable registration missing")
check("com.toolbox.allinone.media.MusicReportScreen(navController, appContainer)" in main, "MUSIC_REPORT screen call missing")
check("MaterialTheme(colorScheme = musicColorScheme(LocalThemeDark.current))" in main, "music theme wrapper missing")
mine = read(MINE_SCREEN)
check('MusicVoyageEntry("听歌报告"' in mine, "MusicMine entry missing")
check("navController.navigate(QfRoutes.MUSIC_REPORT) { launchSingleTop = true }" in mine, "MusicMine navigation missing")
check(mine.find('MusicVoyageEntry("听歌报告"') < mine.find('MusicVoyageEntry("我的歌单"'), "report entry should sit near daily/recognize")

# 分享图片：本地 Canvas + 既有 FileProvider cache_logs，无新权限
image = read(REPORT_IMAGE)
for token in [
    "object MusicReportImage",
    "const val WIDTH = 1080",
    "const val HEIGHT = 1440",
    "fun renderToFile(context: Context, report: MusicReport): File",
    "Bitmap.createBitmap(WIDTH, HEIGHT, Bitmap.Config.ARGB_8888)",
    "Canvas(bitmap)",
    'File(File(context.cacheDir, "logs"), "music_report")',
    "Bitmap.CompressFormat.PNG",
    "dir.listFiles()?.forEach",
    "FileProvider.getUriForFile(context, \"${context.packageName}.fileprovider\", file)",
    "Intent(Intent.ACTION_SEND)",
    'type = "image/png"',
    "Intent.FLAG_GRANT_READ_URI_PERMISSION",
    "QINGFENG MUSIC · 听歌报告",
    "MusicReportText.SHARE_FOOTER",
]:
    check(token in image, f"MusicReportImage missing token: {token}")
for banned in ["java.net", "HttpURLConnection", "okhttp", "http://", "https://", "Retrofit", "WRITE_EXTERNAL_STORAGE", "MANAGE_EXTERNAL_STORAGE", "SYSTEM_ALERT_WINDOW"]:
    check(banned not in image, f"MusicReportImage must not use network/permission: {banned}")
file_paths = read(ROOT / "feature-yunx/src/main/res/xml/file_paths.xml")
check('<cache-path name="cache_logs" path="logs/"' in file_paths, "existing cache_logs FileProvider path missing")
check("androidx.core.content.FileProvider" in read(ROOT / "feature-yunx/src/main/AndroidManifest.xml"), "existing FileProvider declaration missing")
manifest = read(ROOT / "app/src/main/AndroidManifest.xml")
check("MusicReport" not in manifest and "music_report" not in manifest, "report must not add manifest components")

# ---------- 5. 文档 / 公告 / 开源页 / 版本 / 工具数 ----------

app_version = read(APP_VERSION)
r88_id = "v2_6_music_report_r88_2026_12_25"
r87_id = "v2_6_lyrics_offset_r87_2026_12_25"
check(r88_id in app_version and r87_id in app_version, "R88/R87 announcement ids missing")
check(app_version.find(r88_id) < app_version.find(r87_id), "R88 announcement must be above R87")
check("2.6 增强：听歌报告（周/月/年 + 本地分享图）" in app_version, "R88 announcement title missing")
check("ANNOUNCEMENT_BODY_2026_12_25_R88" in app_version and "CHANGELOG_v2.6_R88.md" in app_version, "R88 announcement body missing")
check("未新增工具（工具中心仍 125 项）" in app_version, "R88 announcement should state tool count unchanged")
check("版本号仍为 2.6 / versionCode 26" in app_version, "R88 announcement should keep version 2.6/26")
check("未运行 Gradle 编译与打包" in app_version, "R88 announcement should disclose no Gradle")
check('NAME = "2.6"' in app_version and "CODE = 26" in app_version, "AppVersion must stay 2.6/26")

open_source = read(OPEN_SOURCE)
r88_group = "R88 Voyage 1.1.5 听歌报告"
r87_group = "R87 Voyage 1.1.5 歌词偏移持久化"
check(r88_group in open_source and r87_group in open_source, "OpenSource R88/R87 groups missing")
check(open_source.find(r88_group) < open_source.find(r87_group), "OpenSource R88 must be above R87")
for needle in ["music_report_*", "preview_usage", "不联网", "FileProvider"]:
    check(needle in open_source, f"OpenSource R88 description missing: {needle}")

readme = read(README)
check(re.search(r"当前版本（v2\.6 / versionCode 26，R(8[8-9]|9\d+|1\d{2,}) 持续增强）", readme) is not None, "README version header not updated to R88+")
check(readme.find("R88 增强（Voyage 1.1.5 听歌报告）") < readme.find("R87 增强（Voyage 1.1.5 歌词偏移持久化）"), "README R88 must be above R87")
check("CHANGELOG_v2.6_R88.md" in readme and "reports/ROUND318_R88_VOYAGE_MUSIC_REPORT_20261225.md" in readme, "README R88 doc links missing")
check("未新增工具（工具中心仍 125 项）" in readme, "README R88 tool count note missing")

tools_src = read(TOOLS)
check(count_tool_items(tools_src) == 125, "tool count must remain 125")
gradle = read(ROOT / "app/build.gradle.kts")
check("versionCode = 26" in gradle and 'versionName = "2.6"' in gradle, "app version must stay 2.6/26")
check("music_report" not in gradle and "MusicReport" not in gradle, "report must not add build dependency/config")

# ---------- 6. 变更记录 / 报告 / 经验 ----------

changelog = ROOT / "CHANGELOG_v2.6_R88.md"
report = ROOT / "reports/ROUND318_R88_VOYAGE_MUSIC_REPORT_20261225.md"
ex = Path("/home/user/.doubao/agent_mode/workspace/experience/qingfeng-toolbox-r88-music-report.md")
for path in [changelog, report, ex]:
    check(path.exists(), f"missing R88 doc/experience: {path}")
if changelog.exists():
    cl = read(changelog)
    for needle in ["R88", "听歌报告", "MusicReport.kt", "MusicReportImage.kt", "MusicReportScreen.kt", "未运行 Gradle", "未编译", "music_report_", "未新增工具", "125", "分享图"]:
        check(needle in cl, f"CHANGELOG R88 missing: {needle}")
if report.exists():
    rp = read(report)
    for needle in ["ROUND318", "R88", "MusicReport.kt", "MusicReportImage.kt", "MusicReportScreen.kt", "test_round318_music_report.py", "未运行 Gradle", "未使用平台浏览器", "限制", "preview_usage"]:
        check(needle in rp, f"R88 report missing: {needle}")
if ex.exists():
    ex_text = read(ex)
    for needle in ["R88", "MusicReport.kt", "MusicReportImage.kt", "MusicReportScreen.kt", "踩坑记录", "未编译"]:
        check(needle in ex_text, f"R88 experience missing: {needle}")

# ---------- 7. 词法括号配平 ----------

for path in [REPORT_MODEL, REPORT_IMAGE, REPORT_SCREEN, DOMAIN, USAGE_DAO, USAGE_REPO, USAGE_ENTITY, ROUTES, MAIN_SCREEN, MINE_SCREEN, APP_VERSION, OPEN_SOURCE]:
    check(brackets_balanced(read(path)), f"brackets not balanced: {path.relative_to(ROOT)}")

# ---------- 8. 长程图谱 / 门禁状态节点 ----------

graph_path = ROOT / ".long-horizon/brain/graph-index.json"
loop_path = ROOT / ".long-horizon/loop-state.json"
for path in [graph_path, loop_path]:
    check(path.exists(), f"missing long-horizon file: {path}")
if graph_path.exists():
    graph = json.loads(read(graph_path))
    raw_nodes = graph.get("nodes", {})
    node_ids = set(raw_nodes.keys()) if isinstance(raw_nodes, dict) else {node.get("id") for node in raw_nodes}
    for node_id in ["task-20261225-r88report", "decision-20261225-e88a01", "pattern-20261225-g88c03", "milestone-20261225-h88d04"]:
        check(node_id in node_ids, f"R88 node missing in graph-index: {node_id}")
if loop_path.exists():
    loop_doc = json.loads(read(loop_path))
    loop = loop_doc.get("loop", loop_doc)
    check(loop.get("status") == "complete", "loop-state should be complete after R88")
    checks = loop.get("completion_checks", [])
    check(len(checks) >= 4 and all(bool(item.get("passed")) for item in checks), "R88 completion_checks must all pass")
for node in [
    ".long-horizon/brain/tasks/task-20261225-r88report.md",
    ".long-horizon/brain/decisions/decision-20261225-e88a01.md",
    ".long-horizon/brain/patterns/pattern-20261225-g88c03.md",
    ".long-horizon/brain/milestones/milestone-20261225-h88d04.md",
]:
    check((ROOT / node).exists(), f"missing R88 brain node: {node}")

if errors:
    print(f"R88 music report: {len(errors)} check(s) failed", file=sys.stderr)
    for err in errors:
        print(f"  - {err}", file=sys.stderr)
    sys.exit(1)
print("R88 music report: all static contracts and mirrored pure-function checks passed")