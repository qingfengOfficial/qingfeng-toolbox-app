#!/usr/bin/env python3
"""Round268: 排行榜分页与推荐续流的静态契约检查。

不发起网络请求，只检查源码里关键签名、offset 参数、UI 分页状态与推荐区是否
真的接上，避免“看起来能拉，实际还是一次性 100 首”的回归。
"""
from __future__ import annotations

import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
MEDIA = ROOT / "app/src/main/java/com/toolbox/allinone/media"

checks: list[tuple[str, bool, str]] = []


def read(name: str) -> str:
    return (MEDIA / name).read_text(encoding="utf-8")


def check(label: str, condition: bool, detail: str = "") -> None:
    checks.append((label, condition, detail))


api = read("MusicApiClient.kt")
ncm = read("NcmDirectClient.kt")
lx = read("LxMusicResolver.kt")
screen = read("MusicCatalogScreens.kt")
ui = read("MusicRankingUi.kt")

check(
    "MusicApiClient.toplistAny 有 offset",
    bool(re.search(r"fun toplistAny\([^)]*offset: Int = 0", api)),
)
check(
    "MusicApiClient.rankingForCurrentPlatform 有 offset",
    bool(re.search(r"fun rankingForCurrentPlatform\([^)]*offset: Int = 0", api)),
)
check(
    "网易云榜单向 toplistAny 传 offset",
    "toplistAny(ncmIndex, safeLimit, safeOffset)" in api,
)
check(
    "平台榜单向 discoverRanking 传 offset",
    "discoverRanking(platform, category, safeLimit, safeOffset)" in api,
)

check(
    "NcmDirectClient.toplistGet 有 offset",
    bool(re.search(r"fun toplistGet\([^)]*offset: Int = 0", ncm)),
)
check(
    "NcmDirectClient.toplist 有 offset",
    bool(re.search(r"fun toplist\([^)]*offset: Int = 0", ncm)),
)
check("NcmDirectClient 使用 safeOffset 截取", "safeOffset until end" in ncm)

check(
    "LxMusicResolver.discoverRanking 有 offset",
    bool(re.search(r"fun discoverRanking\([^)]*offset: Int = 0", lx)),
)
check("QQ 榜单使用 song_begin=$safeOffset", "song_begin=$safeOffset" in lx)
check("酷我榜单使用 pn=$page", "pn=$page" in lx)
check("酷狗榜单使用 page=$page", "page=$page" in lx)
check("咪咕搜索按 offset 截取", "drop(safeOffset).take(safeLimit)" in lx)

check("UI 首屏只请求 20 首", "rankingForCurrentPlatform(categoryId, RANKING_PAGE_SIZE, 0)" in screen)
check(
    "UI 下一页 offset 为已请求页偏移",
    bool(re.search(r"rankingForCurrentPlatform\(\s*categoryId,\s*RANKING_PAGE_SIZE,\s*nextOffset", screen)),
)
check("UI 维护 nextOffset", "var nextOffset by remember" in screen and "nextOffset += next.size" in screen)
check("UI 不再一次性预取 100 首", "RANKING_FETCH_LIMIT" not in screen)
check("UI 有 hasMore 状态", "var hasMore by remember" in screen)
check("UI 有推荐流状态", "recommendedSongs" in screen and "recommendationLoaded" in screen)
check("UI 有推荐加载函数", "suspend fun loadRecommendations" in screen)
check("UI 追加前按 rankingKey 去重", "mergeUniqueSongs" in screen and "rankingKey()" in screen)
check("UI 榜单行有 contentType", 'contentType = { _, _ -> "ranking_song" }' in screen)
check("UI 推荐行有 contentType", 'contentType = { _, _ -> "ranking_recommendation" }' in screen)
check("UI 推荐区独立渲染", "RankingRecommendationRow(" in screen)
check(
    "UI 切换分类重置推荐",
    screen.count("recommendationLoaded = false") >= 3,
)

check("推荐行组件存在", "fun RankingRecommendationRow(" in ui)
check("榜尾组件有 hasMore", "hasMore: Boolean" in ui)
check("榜尾组件有推荐状态", "recommendationCount" in ui and "recommendationLoading" in ui)
check("榜尾组件有错误重试", "error != null" in ui)

failed = [item for item in checks if not item[1]]
for label, ok, detail in checks:
    print(("PASS " if ok else "FAIL ") + label + (f"  {detail}" if detail and not ok else ""))
print(f"\n{len(checks) - len(failed)}/{len(checks)} 通过")
if failed:
    sys.exit(1)
