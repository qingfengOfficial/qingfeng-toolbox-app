from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
MEDIA = ROOT / "app/src/main/java/com/toolbox/allinone/media"

rules = (MEDIA / "MusicSearch.kt").read_text(encoding="utf-8")
api = (MEDIA / "MusicApiClient.kt").read_text(encoding="utf-8")
lx = (MEDIA / "LxMusicResolver.kt").read_text(encoding="utf-8")
ncm = (MEDIA / "NcmDirectClient.kt").read_text(encoding="utf-8")

search_any = api[api.index("suspend fun searchAny(keywords: String, limit: Int = 30)"):api.index("/** 排行榜（按模式分派")]

checks = {
    "搜索结果排序规则按播放量降序且热度兜底并保持稳定顺序": all(x in rules for x in [
        "fun sortByPlayCount(songs: List<OnlineSong>): List<OnlineSong>",
        "compareByDescending<OnlineSong> { it.playCount.coerceAtLeast(0L) }",
        ".thenByDescending { it.popularity.coerceAtLeast(0) }",
    ]),
    "OnlineSong 与 LxSearchItem 携带播放量/热度字段": (
        "val playCount: Long = 0L" in api
        and "val playCount: Long = 0L" in lx
        and "val popularity: Int = 0" in lx
        and "popularity = popularity" in api
        and "playCount = playCount" in api
    ),
    "searchAny 全部搜索返回路径均按播放量排序": (
        search_any.count("MusicSearchRules.sortByPlayCount(") >= 5
        and "return MusicSearchRules.sortByPlayCount(mapped)" in search_any
        and "MusicSearchRules.sortByPlayCount(modern)" in search_any
        and "MusicSearchRules.sortByPlayCount(legacy)" in search_any
        and "MusicSearchRules.sortByPlayCount(weapi)" in search_any
        and "return MusicSearchRules.sortByPlayCount(search(keywords, limit))" in search_any
    ),
    "酷我搜索解析每首歌曲的真实播放量 PLAYCNT": (
        r'Regex("""(?m)^PLAYCNT=(\d+)""")' in lx
        and "playCount = valAt(playCounts).toLongOrNull() ?: 0L" in lx
    ),
    "酷狗搜索解析播放量字段并以拥有量/热度兜底": (
        lx.count('playCount = s.optLong("PlayCount", s.optLong("play_count", 0L))') >= 2
        and lx.count('popularity = s.optInt("OwnerCount", s.optInt("HeatLevel", 0))') >= 2
    ),
    "网易云搜索解析播放量字段并保留热度 pop": (
        'popularity = obj.optInt("pop", obj.optInt("popularity", 0))' in api
        and 'playCount = obj.optLong("playCount", obj.optLong("play_count", obj.optLong("listenCount", 0L)))' in api
        and 'popularity = optInt("pop", optInt("popularity", 0))' in ncm
        and 'playCount = optLong("playCount", optLong("play_count", optLong("listenCount", 0L)))' in ncm
        and "playCount = song.playCount" in lx
        and "popularity = song.popularity" in lx
    ),
    "QQ/咪咕搜索保留接口可选的播放量/热度字段": (
        lx.count('playCount = s.optLong("play_count", s.optLong("playCount", s.optLong("listen_num", 0L)))') >= 2
        and lx.count('popularity = s.optInt("popularity", 0)') >= 3
        and 'playCount = s.optLong("playCount", s.optLong("play_count", 0L))' in lx
    ),
    "聚合搜索合并重复歌曲时保留更高播放量与热度": (
        "playCount = maxOf(exist.playCount, item.playCount)" in lx
        and "popularity = maxOf(exist.popularity, item.popularity)" in lx
    ),
}

for label, ok in checks.items():
    print(("PASS" if ok else "FAIL") + "  " + label)
failed = [k for k, v in checks.items() if not v]
if failed:
    raise SystemExit(f"{len(failed)} checks failed")
print(f"{len(checks)}/{len(checks)} Round v55 music search play-count sort assertions passed.")
