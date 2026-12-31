#!/usr/bin/env python3
"""R107 静态核对：音乐搜索增强（music_search_* 11 条）。"""
from __future__ import annotations

import re
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
from qf_static_common import (  # noqa: E402
    JAVA, MEDIA, check, check_brand_free, check_common, brackets_balanced, check_text_map, read,
)

TEXT_MAP = check_text_map(MEDIA / "MusicSearchText.kt", "music_search", 11)

new_files = [MEDIA / "MusicSearchText.kt", MEDIA / "MusicSearch.kt"]
check_brand_free(new_files)
for path in new_files + [
    MEDIA / "MusicSearchScreen.kt",
    JAVA / "core/AppVersion.kt",
    JAVA / "ui/screens/OpenSourceScreen.kt",
]:
    check(brackets_balanced(read(path)), f"{path.name} brackets unbalanced")

model_src = read(MEDIA / "MusicSearch.kt")
for token in [
    "data class MusicSearchLocalHit(",
    "val uri: String,",
    "val title: String,",
    "val artist: String,",
    "val album: String,",
    "val durationMs: Long,",
    "object MusicSearchRules",
    "const val LOCAL_RESULT_LIMIT = 6",
    "const val RELATED_LIMIT = 8",
    "fun forQuery(keyword: String): String = MusicSearchText.FOR.format(keyword.trim())",
    "fun localSectionTitle(count: Int): String = \"${MusicSearchText.LOCAL}（${count}）\"",
    "fun normalize(value: String): String =",
    ".lowercase(Locale.ROOT).filter { it.isLetterOrDigit() }",
    "fun matchesLocal(hit: MusicSearchLocalHit, keyword: String): Boolean",
    "val haystack = normalize(hit.title + hit.artist + hit.album)",
    "parts.all { haystack.contains(it) }",
    "fun filterLocal(",
    "title == joined -> 0",
    "title.startsWith(joined) -> 1",
    "title.contains(joined) -> 2",
    "else -> 3",
    ".thenBy { it.title.lowercase(Locale.ROOT) }",
    ".take(limit.coerceAtLeast(1))",
    "fun relatedQueries(",
    "val seen = linkedSetOf<String>()",
    "candidateKey.contains(queryKey) || queryKey.contains(candidateKey)",
    "if (output.size >= limit.coerceAtLeast(1)) break",
    "fun shouldOfferAllSources(platform: MusicSourceStore.SearchPlatform): Boolean =",
    "platform != MusicSourceStore.SearchPlatform.AGGREGATE",
]:
    check(token in model_src, f"MusicSearch.kt missing: {token}")

screen_src = read(MEDIA / "MusicSearchScreen.kt")
for token in [
    "import androidx.compose.material.icons.filled.MusicNote",
    "var localLibrary by remember { mutableStateOf<List<LibrarySong>?>(null) }",
    "var localResults by remember { mutableStateOf<List<MusicSearchLocalHit>>(emptyList()) }",
    "LaunchedEffect(searched, query, searchType)",
    "localLibrary ?: runCatching { scanAudioLibrary(context) }",
    "MusicSearchRules.filterLocal(",
    "MusicSearchLocalHit(",
    "keyword = query,",
    "MusicSearchRules.relatedQueries(query, history, hotWords)",
    "val relatedQueries = remember(query, searched, history, hotWords)",
    "MusicSearchText.CLOSE",
    "MusicSearchText.PLACEHOLDER",
    "MusicSearchText.OPEN",
    "MusicSearchText.CLEAR",
    "MusicSearchText.HINT",
    "MusicSearchText.ALL_SOURCES",
    "MusicSearchRules.forQuery(query)",
    "MusicSearchRules.localSectionTitle(localResults.size)",
    "MusicSearchRules.shouldOfferAllSources(platform)",
    "LocalSearchResultRow(hit)",
    "MediaPlayerRoute.create(Uri.parse(hit.uri))",
    "SearchEmptyBlock(",
    "detail = message,",
    "offerAllSources = MusicSearchRules.shouldOfferAllSources(platform),",
    "MusicSearchText.NONE",
    "MusicSearchText.TRY_ALL",
    "SearchRelatedBlock(relatedQueries) { kw -> doSearch(kw) }",
    "MusicSearchText.SUGGEST",
    "MusicSourceStore.SearchPlatform.AGGREGATE",
    "MusicSourceStore.setSearchPlatform(context, platform)",
    "doSearch(query)",
    "contentDescription = MusicSearchText.LOCAL",
    "// R107：资料库中——本机 MediaStore 曲库命中，仅本地过滤，不联网。",
]:
    check(token in screen_src, f"MusicSearchScreen.kt missing: {token}")

# 所有 11 条文案常量都必须在新增规则或搜索页中被引用（FOR / LOCAL 经规则引用）。
combined = model_src + "\n" + screen_src
for ident in TEXT_MAP:
    check(f"MusicSearchText.{ident}" in combined, f"MusicSearchText.{ident} is never referenced")

# 规则语义镜像（与 Kotlin 实现保持同一约定）：分词匹配 + 标题分档排序 + 相关词互相包含。
def normalize(value: str) -> str:
    return "".join(ch for ch in value.lower() if ch.isalnum())


def matches_local(hit: tuple[str, str, str, str], keyword: str) -> bool:
    parts = [normalize(p) for p in keyword.strip().split() if normalize(p)]
    if not parts:
        return False
    hay = normalize(hit[0] + hit[1] + hit[2])
    return all(p in hay for p in parts)


def filter_local(songs, keyword, limit=6):
    parts = [normalize(p) for p in keyword.strip().split() if normalize(p)]
    if not parts:
        return []
    joined = "".join(parts)

    def rank(hit):
        title = normalize(hit[0])
        if title == joined:
            return 0
        if title.startswith(joined):
            return 1
        if joined in title:
            return 2
        return 3

    rows = [s for s in songs if matches_local(s, keyword)]
    rows.sort(key=lambda s: (rank(s), s[0].lower()))
    return rows[: max(1, limit)]


songs = [
    ("我的晴天", "某歌手", "专辑", "u3"),
    ("晴天", "周杰伦", "叶惠美", "u1"),
    ("晴天娃娃", "某歌手", "专辑", "u2"),
    ("雨天", "周杰伦", "晴天专辑", "u4"),
    ("七里香", "周杰伦", "七里香", "u5"),
]
ordered = [r[3] for r in filter_local(songs, "晴天")]
check(ordered == ["u1", "u2", "u3", "u4"], f"local ranking mismatch: {ordered}")
check([r[3] for r in filter_local(songs, "周杰伦 晴天")] == ["u1", "u4"],
      "multi-token local match should require all tokens")
check(filter_local(songs, "") == [], "blank keyword should return no local hits")
check(len(filter_local(songs, "周杰伦")) == 3 and len(filter_local(songs, "周杰伦", limit=2)) == 2,
      "local limit mismatch")


def related_queries(keyword, history, hot, limit=8):
    q = keyword.strip()
    qk = normalize(q)
    if not qk:
        return []
    seen = set()
    out = []
    for raw in list(history) + list(hot):
        c = raw.strip()
        if not c:
            continue
        ck = normalize(c)
        if not ck or ck == qk or ck in seen:
            continue
        seen.add(ck)
        if qk in ck or ck in qk:
            out.append(c)
            if len(out) >= max(1, limit):
                break
    return out


related = related_queries("晴天", ["晴天", "晴天吉他", "七里香", "周杰伦 晴天"], ["晴天娃娃", "阴天"])
check(related == ["晴天吉他", "周杰伦 晴天", "晴天娃娃"], f"related queries mismatch: {related}")
check(related_queries("晴天", ["晴天", "七里香"], ["阴天"]) == [], "unrelated words must not fill suggestions")
check(related_queries("周杰伦", [], ["周杰伦", "周杰伦 晴天", "林俊杰"]) == ["周杰伦 晴天"],
      "hot words should only keep containing candidates")
check(related_queries("  ", ["晴天"], ["晴天娃娃"]) == [], "blank keyword should return no related")

check_common(
    "R107", "v2_6_music_search_r107_2026_12_26", "v2_6_music_profile_r106_2026_12_25",
    "ANNOUNCEMENT_BODY_2026_12_26_R107", "ANNOUNCEMENT_BODY_2026_12_25_R106",
    "R107 Voyage 1.1.5 音乐搜索增强（资料库中 / 全部平台 / 相关搜索）",
    "R106 Voyage 1.1.5 听歌画像（活跃天数 / 完播率 / 音源与榜单）",
    "R107 增强（Voyage 1.1.5 音乐搜索增强 / 资料库中与全部平台）", "R106 增强（Voyage 1.1.5 听歌画像 / 活跃天数与完播率）",
    "CHANGELOG_v2.6_R107.md", "reports/ROUND337_R107_VOYAGE_MUSIC_SEARCH_20261226.md", "qingfeng-toolbox-r107-music-search.md",
    ["音乐", "搜索", "music_search_*", "11 条", "MusicSearchText.kt", "MusicSearch.kt", "MusicSearchScreen.kt",
     "资料库中", "全部平台", "相关搜索", "125 项", "2.6 / versionCode 26", "未运行 Gradle"],
    ["music_search_*", "11 条", "MusicSearchText.kt", "MusicSearch.kt", "MusicSearchRules", "MusicSearchScreen.kt",
     "MediaStore", "不新增工具/依赖/权限/Service/资产", "未接入参考在线接口"],
    ["CHANGELOG_v2.6_R107.md", "ROUND337_R107_VOYAGE_MUSIC_SEARCH_20261226.md", "MusicSearch.kt",
     "MusicSearchScreen.kt", "125 项", "未编译", "只读 MediaStore"],
    ["R107", "music_search_*", "11 条", "MusicSearchText.kt", "MusicSearch.kt", "MusicSearchRules",
     "MusicSearchScreen.kt", "未运行 Gradle", "125 项", "MediaStore"],
    ["ROUND337", "R107", "music_search_*", "11 条", "未运行 Gradle", "125 项", "MediaStore"],
)
print("PASS R107: music_search_* 11 条静态核对")