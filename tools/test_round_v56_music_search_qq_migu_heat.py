from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
MEDIA = ROOT / "app/src/main/java/com/toolbox/allinone/media"

lx = (MEDIA / "LxMusicResolver.kt").read_text(encoding="utf-8")
rules = (MEDIA / "MusicSearch.kt").read_text(encoding="utf-8")

migu_start = lx.index("private suspend fun searchMigu(keywords: String")
migu_end = lx.index("private suspend fun searchQq(keywords: String")
migu = lx[migu_start:migu_end]

qq_start = lx.index("private suspend fun searchQq(keywords: String")
qq_end = lx.index("QQ 搜索匿名备用通道", qq_start)
qq = lx[qq_start:qq_end]

enrich_qq_start = lx.index("private fun enrichQqFavCounts(items: List<LxSearchItem>)")
enrich_qq_end = lx.index("/** QQ 搜索匿名兜底", enrich_qq_start)
enrich_qq = lx[enrich_qq_start:enrich_qq_end]

checks = {
    "咪咕搜索条目保留单曲详情 ID（contentId/id）": (
        'val miguContentId: String = ""' in lx
        and 'miguContentId = s.optString("contentId").ifBlank { s.optString("id") }' in migu
    ),
    "咪咕搜索对最终结果补全真实播放量（先截取再补全）": (
        "val selected = collected.values.drop(safeOffset).take(safeLimit)" in migu
        and "return enrichMiguPlayCounts(selected)" in migu
        and "private suspend fun enrichMiguPlayCounts(items: List<LxSearchItem>)" in migu
    ),
    "咪咕详情接口 resourceinfo.do 解析 opNumItem 的 playNum/keepNum": all(x in migu for x in [
        "https://app.c.nf.migu.cn/MIGUM2.0/v1.0/content/resourceinfo.do",
        "needSimple=00&resourceType=2&resourceId=",
        'resource.optJSONObject(0)?.optJSONObject("opNumItem")',
        'op.optLong("playNum", 0L)',
        'op.optString("playNum").toLongOrNull()',
        'op.optLong("keepNum", 0L)',
        "playCount = maxOf(item.playCount, playNum)",
        "keepNum.coerceIn(0L, Int.MAX_VALUE.toLong()).toInt()",
    ]),
    "咪咕详情补全使用并发分片且单条失败保留原结果": (
        "items.chunked(8).flatMap" in migu
        and "runCatching { fetchMiguOpNumItem(resourceId) }.getOrNull()" in migu
    ),
    "QQ 搜索三条通道（直连/shc/smartbox）全部补收藏热度": (
        "if (direct.isNotEmpty()) return@withContext enrichQqFavCounts(direct)" in qq
        and "if (shc.isNotEmpty()) return@withContext enrichQqFavCounts(shc)" in qq
        and "enrichQqFavCounts(searchQqSmartbox(keywords, limit))" in qq
    ),
    "QQ 收藏热度使用官方收藏数接口并批量传 songid": all(x in enrich_qq for x in [
        '"music.musicasset.SongFavRead"',
        '"GetSongFansNumberById"',
        'put("v_songid", JSONArray().apply { ids.forEach { put(it) } })',
        'put("uin", "0")',
        'data.optJSONObject("m_numbers")',
        'data.optJSONObject("m_show")',
        "heat.coerceAtMost(Int.MAX_VALUE.toLong()).toInt()",
        "if (heat != null && heat > item.popularity) item.copy(popularity = heat) else item",
    ]),
    "QQ 展示热度 m_show 支持亿/w/万 与 + 后缀": all(x in enrich_qq for x in [
        'raw.trim().removeSuffix("+")',
        'text.endsWith("亿") -> 100_000_000.0',
        'text.endsWith("w", ignoreCase = true) || text.endsWith("万") -> 10_000.0',
        "text.trimEnd('亿', 'w', 'W', '万').trim().toDoubleOrNull()",
    ]),
    "排序规则仍为真实播放量优先、平台热度兜底且稳定": all(x in rules for x in [
        "fun sortByPlayCount(songs: List<OnlineSong>): List<OnlineSong>",
        "compareByDescending<OnlineSong> { it.playCount.coerceAtLeast(0L) }",
        ".thenByDescending { it.popularity.coerceAtLeast(0) }",
    ]),
}

for label, ok in checks.items():
    print(("PASS" if ok else "FAIL") + "  " + label)
failed = [k for k, v in checks.items() if not v]
if failed:
    raise SystemExit(f"{len(failed)} checks failed")
print(f"{len(checks)}/{len(checks)} Round v56 music play-count QQ/Migu assertions passed.")
